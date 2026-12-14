package com.example.pawinder_server.entity_classes;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "pet")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Pet {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pet")
    private Integer id;

    @Column(name = "api_pet_id", nullable = false)
    private String apiPetId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_type", nullable = false)
    private PetType type;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_shelter")
    private Shelter shelter;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_sex")
    private Sex sex;

    @Column(name = "name", length = 45)
    private String name;

    @Column(name = "breed", length = 120)
    private String breed;

    @Column(name = "birthday")
    private LocalDate birthday;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "habits", columnDefinition = "TEXT")
    private String habits;

    @Column(name = "temperament", columnDefinition = "TEXT")
    private String temperament;

    @Column(name = "activity_level", length = 30)
    private String activityLevel;

    @Column(name = "photo_url")
    private String photoUrl;

    public Integer getId() { return id; }
    public String getApiPetId() { return apiPetId; }
    public PetType getType() { return type; }
    public Sex getSex() { return sex; }
    public Shelter getShelter() { return shelter; }
    public String getName() { return name; }
    public String getBreed() { return breed; }
    public LocalDate getBirthday() { return birthday; }
    public String getDescription() { return description; }
    public String getHabits() { return habits; }
    public String getTemperament() { return temperament; }
    public String getActivityLevel() { return activityLevel; }
    public String getPhotoUrl() { return photoUrl; }

    public void setId(Integer id) { this.id = id; }
    public void setApiPetId(String apiPetId) { this.apiPetId = apiPetId; }
    public void setType(PetType type) { this.type = type; }
    public void setSex(Sex sex) { this.sex = sex; }
    public void setShelter(Shelter shelter) { this.shelter = shelter; }
    public void setName(String name) { this.name = name; }
    public void setBreed(String breed) { this.breed = breed; }
    public void setBirthday(LocalDate birthday) { this.birthday = birthday; }
    public void setDescription(String description) { this.description = description; }
    public void setHabits(String habits) { this.habits = habits; }
    public void setTemperament(String temperament) { this.temperament = temperament; }
    public void setActivityLevel(String activityLevel) { this.activityLevel = activityLevel; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
}
