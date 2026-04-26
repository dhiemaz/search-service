package com.wego.flight.search.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "airports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AirportEntity {

    @Id
    @Column(name = "iata_code", length = 3, nullable = false)
    private String iataCode;

    @Column(name = "name", nullable = false)
    private String name;
}
