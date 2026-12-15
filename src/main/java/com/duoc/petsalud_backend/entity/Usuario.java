package com.duoc.petsalud_backend.entity;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Inheritance(strategy = InheritanceType.JOINED)
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // this is the login token
    @Column(nullable=false, unique= true)
    private String email;

    @Column(nullable = false)
    private String password;

    private String nombre;
    private String apellido;
    private String telefono;
    private String direccion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Rol rol;

    @Builder.Default
    private boolean activo = true;

    @OneToMany(mappedBy="propietario")
    private List<Mascota> mascotas = new ArrayList<>();

    @OneToMany(mappedBy="cliente")
    private List<Venta> ventas = new ArrayList<>();

}
