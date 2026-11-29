package com.brewbliss.repository;

import com.brewbliss.domain.OtpChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, Long> {
    Optional<OtpChallenge> findFirstByIdentifierOrderByCreatedAtDesc(String identifier);
    Optional<OtpChallenge> findFirstByIdentifierAndPurposeOrderByCreatedAtDesc(String identifier, String purpose);
    void deleteByIdentifier(String identifier);
}
