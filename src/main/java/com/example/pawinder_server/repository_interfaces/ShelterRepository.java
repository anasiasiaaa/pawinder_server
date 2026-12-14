package com.example.pawinder_server.repository_interfaces;

import com.example.pawinder_server.entity_classes.Shelter;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ShelterRepository extends JpaRepository<Shelter, Integer> {
    List<Shelter> findAllByOrderByIdAsc();
}
