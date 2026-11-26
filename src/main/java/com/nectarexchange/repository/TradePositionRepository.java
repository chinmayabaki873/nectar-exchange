package com.nectarexchange.repository;

import com.nectarexchange.model.TradePosition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TradePositionRepository extends JpaRepository<TradePosition, Long> {
    List<TradePosition> findByUserEmailIgnoreCaseAndStatusOrderByOpenedAtDesc(String userEmail, String status);
    List<TradePosition> findTop20ByUserEmailIgnoreCaseAndStatusNotOrderByClosedAtDesc(String userEmail, String status);
}