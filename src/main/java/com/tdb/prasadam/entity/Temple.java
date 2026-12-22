package com.tdb.prasadam.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Reference data, seeded by a migration. */
@Entity
@Table(name = "temples")
public class Temple {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    protected Temple() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
