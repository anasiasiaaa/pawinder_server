package com.example.pawinder_server.entity_classes;

import jakarta.persistence.*;

@Entity
@Table(name = "avatar")
public class Avatar {
    @Id
    @Column(name = "id_avatar")
    private Integer id;

    @Column(name = "image_name")
    private String imageName;

    public Integer getId() { return id; }
    public String getImageName() { return imageName; }
}
