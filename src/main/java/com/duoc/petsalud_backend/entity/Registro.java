package com.duoc.petsalud_backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Registro {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private String diagnostico;
    private String prognosis;

    @OneToMany(mappedBy = "registro", cascade = CascadeType.ALL)
    private List<Venta> ventas = new ArrayList<>();

    @OneToMany(mappedBy = "registro", cascade = CascadeType.ALL)
    private List<Cita> citas = new ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "mascota_id")
    private Mascota mascota;

    @ManyToOne
    @JoinColumn(name = "trabajador_id")
    private Trabajador trabajador;

}
