package com.duoc.petsalud_backend.entity;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
public class Mascota {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private String nombre;
    private String especie;
    private String raza;
    private String sexo;
    private String observaciones;

    @ManyToOne
    @JoinColumn(name="usuario_id")
    private Usuario propietario;

    @OneToMany(mappedBy = "mascota")
    private List<Registro> registros = new ArrayList<>();
}
