package com.swapify.model;

// Plain model class representing a skill category (e.g. Programming, Music, Design).
// Matches the "categories" table in the MySQL database.
public class Category {

    private Integer id;
    private String name;

    // Default constructor
    public Category() {
    }

    // Parameterized constructor
    public Category(Integer id, String name) {
        this.id = id;
        this.name = name;
    }

    // Getters and Setters
    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
