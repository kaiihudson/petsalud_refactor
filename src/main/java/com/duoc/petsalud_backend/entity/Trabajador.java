package com.duoc.petsalud_backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
public class Trabajador extends Usuario{
    private LocalTime inicioTurno;
    private LocalTime finTurno;

    @OneToMany (mappedBy = "trabajador")
    private List<Cita> citas = new ArrayList<>();

    @OneToMany (mappedBy = "trabajador")
    private List<Registro> registros = new ArrayList<>();

}
