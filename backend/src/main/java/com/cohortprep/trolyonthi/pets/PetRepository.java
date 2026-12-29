package com.cohortprep.trolyonthi.pets;

import org.springframework.data.jpa.repository.JpaRepository;

interface PetRepository extends JpaRepository<StudentPet, Long> {}
