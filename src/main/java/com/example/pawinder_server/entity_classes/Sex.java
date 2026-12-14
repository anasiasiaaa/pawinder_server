package com.example.pawinder_server.entity_classes;

import jakarta.persistence.*;

@Entity
@Table(name = "sex")
public class Sex {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_sex")
    private Integer id;

    @Column(name = "sex_name", nullable = false, unique = true)
    private String sexName;

    public Integer getId() { return id; }
    public String getSexName() { return sexName; }
    public void setId(Integer id) { this.id = id; }
    public void setSexName(String sexName) { this.sexName = sexName; }
}
