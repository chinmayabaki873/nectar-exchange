package com.nectarexchange.repository;

import com.nectarexchange.model.LearningProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface LearningProgressRepository extends JpaRepository<LearningProgress, Long> {
    Optional<LearningProgress> findByUserEmailIgnoreCase(String userEmail);
}