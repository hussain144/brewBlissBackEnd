package com.brewbliss.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "roles")
public class Role {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING)
    @Column(unique = true, nullable = false)
    private Enums.RoleName name;
    public Role() {}
    public Role(Enums.RoleName name) { this.name = name; }
    public Long getId() { return id; }
    public Enums.RoleName getName() { return name; }
}
