package vn.datsan.backend.venue.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.Sport;

public interface SportRepository extends JpaRepository<Sport, UUID> {
}
