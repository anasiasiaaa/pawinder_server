package com.example.pawinder_server.controllers;

import com.example.pawinder_server.entity_classes.Avatar;
import com.example.pawinder_server.entity_classes.User;
import com.example.pawinder_server.repository_interfaces.AvatarRepository;
import com.example.pawinder_server.repository_interfaces.CityRepository;
import com.example.pawinder_server.repository_interfaces.CountryRepository;
import com.example.pawinder_server.repository_interfaces.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.example.pawinder_server.entity_classes.Avatar;

class ProfileControllerAvatarTest {

    private UserRepository users;
    private AvatarRepository avatars;
    private ProfileController controller;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        avatars = mock(AvatarRepository.class);
        controller = new ProfileController(
                users, mock(CountryRepository.class), mock(CityRepository.class), avatars);
    }

    @Test
    void updateAvatarSavesChosenAvatar() {
        User u = new User();
        when(users.findById(1)).thenReturn(Optional.of(u));

        Avatar avatar = mock(Avatar.class);
        when(avatar.getId()).thenReturn(3);
        when(avatars.findById(3)).thenReturn(Optional.of(avatar));

        ResponseEntity<?> r = controller.updateAvatar(
                1, new ProfileController.AvatarUpdateRequest(3));

        assertEquals(HttpStatus.OK, r.getStatusCode());
        assertEquals(3, u.getAvatarId());
        verify(users).save(u);
    }

    @Test
    void updateAvatarRejectsUnknownAvatar() {
        when(users.findById(1)).thenReturn(Optional.of(new User()));
        when(avatars.existsById(99)).thenReturn(false);

        ResponseEntity<?> r = controller.updateAvatar(1, new ProfileController.AvatarUpdateRequest(99));

        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
        verify(users, never()).save(any());
    }

    @Test
    void updateAvatarUnknownUserIs404() {
        when(users.findById(7)).thenReturn(Optional.empty());

        ResponseEntity<?> r = controller.updateAvatar(7, new ProfileController.AvatarUpdateRequest(1));

        assertEquals(HttpStatus.NOT_FOUND, r.getStatusCode());
    }
}
