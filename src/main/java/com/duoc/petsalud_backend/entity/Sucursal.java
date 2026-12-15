package com.duoc.petsalud_backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Sucursal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    private String direccion;

    @OneToMany(mappedBy = "sucursal")
    private List<Gerente> gerentes = new ArrayList<>();

    @OneToMany(mappedBy = "sucursal")
    private List<Producto> productos = new ArrayList<>();
}
