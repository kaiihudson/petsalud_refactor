package com.duoc.petsalud_backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Producto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private String nombre;
    private int stock;

    @ManyToOne
    @JoinColumn(name = "proveedor")
    private Proveedor proveedor;

    @ManyToOne
    @JoinColumn(name = "sucursal")
    private Sucursal sucursal;

}
