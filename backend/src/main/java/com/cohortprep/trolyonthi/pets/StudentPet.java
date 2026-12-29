package com.cohortprep.trolyonthi.pets;

import jakarta.persistence.*;

@Entity
@Table(name = "student_pets")
class StudentPet {
    @Id @Column(name = "owner_id")
    private Long ownerId;
    @Column(name = "pet_name", length = 20)
    private String name;
    @Column(length = 12)
    private String species;
    @Column(length = 12)
    private String coat;
    @Column(length = 12)
    private String accessory;
    @Column(name = "dock_edge", length = 12)
    private String edge;
    @Column(name = "dock_percent")
    private int percent;
    private boolean visible;
    private boolean skipped;

    protected StudentPet() {}

    StudentPet(Long ownerId, PetDto.Settings settings) {
        this.ownerId = ownerId;
        skipped = settings == null;
        if (skipped) settings = new PetDto.Settings("Bắp", "bird", "blue", "glasses", "right", 76, false);
        name = settings.name().strip();
        species = settings.species();
        coat = settings.coat();
        accessory = settings.accessory();
        edge = settings.edge();
        percent = settings.percent();
        visible = settings.visible();
    }

    PetDto.Profile profile() {
        return new PetDto.Profile(false, skipped ? null :
                new PetDto.Settings(name, species, coat, accessory, edge, percent, visible));
    }

    boolean active() {
        return visible && !skipped;
    }
}
