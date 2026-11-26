package com.nectarexchange.service;

import com.nectarexchange.model.AppUser;
import com.nectarexchange.model.TradePosition;
import com.nectarexchange.repository.TradePositionRepository;
import com.nectarexchange.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Service
public class PaperTradingService {

    public record FeeBreakdown(BigDecimal notionalInr, double feeRatePct,
                               BigDecimal tradingFeeInr, BigDecimal gstInr, BigDecimal totalFeeInr) {}

    private final TradePositionRepository positionRepo;
    private final UserRepository userRepo;

    public PaperTradingService(TradePositionRepository positionRepo, UserRepository userRepo) {
        this.positionRepo = positionRepo;
        this.userRepo = userRepo;
    }

    public FeeBreakdown calculateFee(String symbol, BigDecimal marginInr, int leverage, boolean isMaker) {
        BigDecimal notional = marginInr.multiply(BigDecimal.valueOf(leverage));
        String sym = symbol == null ? "" : symbol.toUpperCase();

        double ratePct;
        if (sym.equals("XAUTUSD") || sym.equals("PAXGUSD") || sym.equals("SLVONUSD")) {
            ratePct = 0.01; // Gold & Silver RWAs: 0.01%
        } else if (sym.contains("NVDA") || sym.endsWith("XUSD") || sym.endsWith("BUSD")) {
            ratePct = 0.02; // US Stock RWA Tokens: 0.02%
        } else {
            ratePct = isMaker ? 0.02 : 0.05; // Crypto Futures: 0.05% Taker, 0.02% Maker
        }

        BigDecimal tradingFee = notional.multiply(BigDecimal.valueOf(ratePct / 100.0))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal gst = tradingFee.multiply(new BigDecimal("0.18"))
                .setScale(2, RoundingMode.HALF_UP);
        return new FeeBreakdown(notional.setScale(2, RoundingMode.HALF_UP), ratePct,
                tradingFee, gst, tradingFee.add(gst));
    }

    @Transactional
    public TradePosition openMarketOrder(AppUser user, String symbol, String side,
                                         double entryPriceUsd, BigDecimal marginInr,
                                         int leverage, BigDecimal stopLossUsd, BigDecimal takeProfitUsd) {
        if (marginInr == null || marginInr.compareTo(new BigDecimal("100")) < 0) {
            throw new IllegalArgumentException("Minimum margin is \u20B9100.");
        }
        AppUser freshUser = userRepo.findByEmailIgnoreCase(user.getEmail())
                .orElseThrow(() -> new IllegalStateException("User not found."));

        FeeBreakdown entryFee = calculateFee(symbol, marginInr, leverage, false);
        BigDecimal totalRequired = marginInr.add(entryFee.totalFeeInr());

        if (freshUser.getVirtualBalanceInr().compareTo(totalRequired) < 0) {
            throw new IllegalArgumentException("Insufficient margin. Need \u20B9" + totalRequired
                    + " (Margin \u20B9" + marginInr + " + Fee & GST \u20B9" + entryFee.totalFeeInr() + ").");
        }

        // Deduct Margin + Entry Fee + 18% GST
        freshUser.setVirtualBalanceInr(freshUser.getVirtualBalanceInr().subtract(totalRequired));
        userRepo.save(freshUser);

        double liqFactor = 0.90 / leverage;
        double liqPrice = "LONG".equalsIgnoreCase(side)
                ? entryPriceUsd * (1.0 - liqFactor)
                : entryPriceUsd * (1.0 + liqFactor);

        TradePosition pos = new TradePosition();
        pos.setUserEmail(freshUser.getEmail());
        pos.setSymbol(symbol.toUpperCase());
        pos.setSide(side.toUpperCase());
        pos.setLeverage(leverage);
        pos.setEntryPriceUsd(BigDecimal.valueOf(entryPriceUsd).setScale(4, RoundingMode.HALF_UP));
        pos.setMarginInr(marginInr.setScale(2, RoundingMode.HALF_UP));
        pos.setLiquidationPriceUsd(BigDecimal.valueOf(Math.max(0.0001, liqPrice)).setScale(4, RoundingMode.HALF_UP));
        pos.setStopLossUsd(stopLossUsd);
        pos.setTakeProfitUsd(takeProfitUsd);
        pos.setEntryFeeInr(entryFee.tradingFeeInr());
        pos.setTotalGstInr(entryFee.gstInr());
        pos.setStatus("OPEN");

        return positionRepo.save(pos);
    }

    public BigDecimal calculateUnrealizedPnlInr(TradePosition pos, double currentPriceUsd) {
        double entry = pos.getEntryPriceUsd().doubleValue();
        double priceDiffPct = "LONG".equalsIgnoreCase(pos.getSide())
                ? (currentPriceUsd - entry) / entry
                : (entry - currentPriceUsd) / entry;
        double pnl = pos.getMarginInr().doubleValue() * pos.getLeverage() * priceDiffPct;
        return BigDecimal.valueOf(pnl).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional
    public TradePosition closePosition(Long positionId, double exitPriceUsd, String closeStatus) {
        TradePosition pos = positionRepo.findById(positionId)
                .orElseThrow(() -> new IllegalArgumentException("Position not found."));
        if (!"OPEN".equals(pos.getStatus())) {
            return pos;
        }

        BigDecimal grossPnl = calculateUnrealizedPnlInr(pos, exitPriceUsd);
        FeeBreakdown exitFee = calculateFee(pos.getSymbol(), pos.getMarginInr(), pos.getLeverage(), false);

        // Net Realized PnL = Gross PnL - Entry Fee - Exit Fee - Total GST
        BigDecimal totalCharges = pos.getEntryFeeInr().add(exitFee.tradingFeeInr())
                .add(pos.getTotalGstInr()).add(exitFee.gstInr());
        BigDecimal netPnl = grossPnl.subtract(totalCharges);

        // Wallet receives: Original Margin + Gross PnL - Exit Fee - Exit GST (entry fee was already deducted on open)
        BigDecimal returnedToWallet = pos.getMarginInr().add(grossPnl).subtract(exitFee.totalFeeInr());
        if (returnedToWallet.compareTo(BigDecimal.ZERO) < 0) {
            returnedToWallet = BigDecimal.ZERO;
        }

        AppUser user = userRepo.findByEmailIgnoreCase(pos.getUserEmail()).orElse(null);
        if (user != null) {
            user.setVirtualBalanceInr(user.getVirtualBalanceInr().add(returnedToWallet));
            userRepo.save(user);
        }

        pos.setExitFeeInr(exitFee.tradingFeeInr());
        pos.setTotalGstInr(pos.getTotalGstInr().add(exitFee.gstInr()));
        pos.setStatus(closeStatus);
        pos.setExitPriceUsd(BigDecimal.valueOf(exitPriceUsd).setScale(4, RoundingMode.HALF_UP));
        pos.setRealizedPnlInr(netPnl);
        pos.setClosedAt(Instant.now());
        return positionRepo.save(pos);
    }

    public List<TradePosition> getOpenPositions(String userEmail) {
        return positionRepo.findByUserEmailIgnoreCaseAndStatusOrderByOpenedAtDesc(userEmail, "OPEN");
    }

    public List<TradePosition> getClosedHistory(String userEmail) {
        return positionRepo.findTop20ByUserEmailIgnoreCaseAndStatusNotOrderByClosedAtDesc(userEmail, "OPEN");
    }

    @Transactional
    public List<String> checkAutoTriggers(String userEmail, String symbol, double livePriceUsd) {
        List<String> events = new java.util.ArrayList<>();
        List<TradePosition> open = getOpenPositions(userEmail);
        for (TradePosition pos : open) {
            if (!pos.getSymbol().equalsIgnoreCase(symbol)) continue;
            boolean isLong = "LONG".equalsIgnoreCase(pos.getSide());
            double liq = pos.getLiquidationPriceUsd().doubleValue();

            if ((isLong && livePriceUsd <= liq) || (!isLong && livePriceUsd >= liq)) {
                closePosition(pos.getId(), livePriceUsd, "LIQUIDATED");
                events.add("LIQUIDATED: " + pos.getSymbol() + " " + pos.getSide() + " at $" + String.format("%.2f", livePriceUsd));
                continue;
            }
            if (pos.getStopLossUsd() != null) {
                double sl = pos.getStopLossUsd().doubleValue();
                if ((isLong && livePriceUsd <= sl) || (!isLong && livePriceUsd >= sl)) {
                    closePosition(pos.getId(), livePriceUsd, "STOP_LOSS");
                    events.add("STOP-LOSS HIT: " + pos.getSymbol() + " closed at $" + String.format("%.2f", livePriceUsd));
                    continue;
                }
            }
            if (pos.getTakeProfitUsd() != null) {
                double tp = pos.getTakeProfitUsd().doubleValue();
                if ((isLong && livePriceUsd >= tp) || (!isLong && livePriceUsd <= tp)) {
                    closePosition(pos.getId(), livePriceUsd, "TAKE_PROFIT");
                    events.add("TAKE-PROFIT HIT: " + pos.getSymbol() + " closed at $" + String.format("%.2f", livePriceUsd));
                }
            }
        }
        return events;
    }
}