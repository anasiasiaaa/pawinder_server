package com.example.pawinder_server.repository_interfaces;

import com.example.pawinder_server.entity_classes.Avatar;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AvatarRepository extends JpaRepository<Avatar, Integer> {
    List<Avatar> findAllByOrderByIdAsc();
}
