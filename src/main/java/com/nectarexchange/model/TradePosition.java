package com.nectarexchange.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "trade_positions")
public class TradePosition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String userEmail;

    @Column(nullable = false)
    private String symbol;

    @Column(nullable = false)
    private String side;

    @Column(nullable = false)
    private int leverage;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal entryPriceUsd;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal marginInr;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal liquidationPriceUsd;

    @Column(precision = 18, scale = 4)
    private BigDecimal stopLossUsd;

    @Column(precision = 18, scale = 4)
    private BigDecimal takeProfitUsd;

    @Column(precision = 18, scale = 2)
    private BigDecimal entryFeeInr = BigDecimal.ZERO;

    @Column(precision = 18, scale = 2)
    private BigDecimal exitFeeInr = BigDecimal.ZERO;

    @Column(precision = 18, scale = 2)
    private BigDecimal totalGstInr = BigDecimal.ZERO;

    @Column(nullable = false)
    private String status = "OPEN";

    @Column(precision = 18, scale = 4)
    private BigDecimal exitPriceUsd;

    @Column(precision = 18, scale = 2)
    private BigDecimal realizedPnlInr;

    private Instant openedAt = Instant.now();
    private Instant closedAt;

    public TradePosition() {}

    public Long getId() { return id; }
    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }
    public int getLeverage() { return leverage; }
    public void setLeverage(int leverage) { this.leverage = leverage; }
    public BigDecimal getEntryPriceUsd() { return entryPriceUsd; }
    public void setEntryPriceUsd(BigDecimal entryPriceUsd) { this.entryPriceUsd = entryPriceUsd; }
    public BigDecimal getMarginInr() { return marginInr; }
    public void setMarginInr(BigDecimal marginInr) { this.marginInr = marginInr; }
    public BigDecimal getLiquidationPriceUsd() { return liquidationPriceUsd; }
    public void setLiquidationPriceUsd(BigDecimal liquidationPriceUsd) { this.liquidationPriceUsd = liquidationPriceUsd; }
    public BigDecimal getStopLossUsd() { return stopLossUsd; }
    public void setStopLossUsd(BigDecimal stopLossUsd) { this.stopLossUsd = stopLossUsd; }
    public BigDecimal getTakeProfitUsd() { return takeProfitUsd; }
    public void setTakeProfitUsd(BigDecimal takeProfitUsd) { this.takeProfitUsd = takeProfitUsd; }
    public BigDecimal getEntryFeeInr() { return entryFeeInr != null ? entryFeeInr : BigDecimal.ZERO; }
    public void setEntryFeeInr(BigDecimal entryFeeInr) { this.entryFeeInr = entryFeeInr; }
    public BigDecimal getExitFeeInr() { return exitFeeInr != null ? exitFeeInr : BigDecimal.ZERO; }
    public void setExitFeeInr(BigDecimal exitFeeInr) { this.exitFeeInr = exitFeeInr; }
    public BigDecimal getTotalGstInr() { return totalGstInr != null ? totalGstInr : BigDecimal.ZERO; }
    public void setTotalGstInr(BigDecimal totalGstInr) { this.totalGstInr = totalGstInr; }
    public BigDecimal getTotalChargesInr() { return getEntryFeeInr().add(getExitFeeInr()).add(getTotalGstInr()); }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getExitPriceUsd() { return exitPriceUsd; }
    public void setExitPriceUsd(BigDecimal exitPriceUsd) { this.exitPriceUsd = exitPriceUsd; }
    public BigDecimal getRealizedPnlInr() { return realizedPnlInr; }
    public void setRealizedPnlInr(BigDecimal realizedPnlInr) { this.realizedPnlInr = realizedPnlInr; }
    public Instant getOpenedAt() { return openedAt; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
}