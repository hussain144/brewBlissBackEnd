package com.brewbliss.repository;

import com.brewbliss.domain.EmailLinkChallenge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailLinkChallengeRepository extends JpaRepository<EmailLinkChallenge, Long> {
    Optional<EmailLinkChallenge> findFirstByIdentifierOrderByCreatedAtDesc(String identifier);
    Optional<EmailLinkChallenge> findByTokenHash(String tokenHash);
    void deleteByIdentifier(String identifier);
}
