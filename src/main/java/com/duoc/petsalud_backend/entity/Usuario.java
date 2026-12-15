package com.duoc.petsalud_backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Inheritance(strategy = InheritanceType.JOINED)
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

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

    @OneToMany(mappedBy="propietario", cascade= CascadeType.ALL)
    private List<Mascota> mascotas;

    @OneToMany(mappedBy="cliente", cascade = CascadeType.ALL)
    private List<Venta> ventas;

}
