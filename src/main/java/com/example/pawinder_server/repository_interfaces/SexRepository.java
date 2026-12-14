package com.example.pawinder_server.repository_interfaces;

import com.example.pawinder_server.entity_classes.Sex;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SexRepository extends JpaRepository<Sex, Integer> {
    Optional<Sex> findBySexName(String sexName);
}
