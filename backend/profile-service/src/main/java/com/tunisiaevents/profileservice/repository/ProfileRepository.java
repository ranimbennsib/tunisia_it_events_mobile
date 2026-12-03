package com.tunisiaevents.profileservice.repository;

import com.tunisiaevents.profileservice.entity.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

    Optional<Profile> findByAccountId(Long accountId);

    boolean existsByAccountId(Long accountId);
}