package com.example.pawinder_server.entity_classes;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

@Entity
@Table(name = "shelter")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Shelter {
    @Id @Column(name = "id_shelter") private Integer id;
    @Column(name = "name_shelter") private String name;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "city") private City city;
    @Column(name = "address") private String address;
    @Column(name = "phone") private String phone;
    public Integer getId() { return id; }
    public String getName() { return name; }
    public City getCity() { return city; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
}
