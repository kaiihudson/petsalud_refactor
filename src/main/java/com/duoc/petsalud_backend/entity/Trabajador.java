package com.duoc.petsalud_backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.OneToMany;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalTime;
import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Entity
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
@Data
@Inheritance(strategy = InheritanceType.JOINED)
public class Trabajador extends Usuario{
    private LocalTime inicioTurno;
    private LocalTime finTurno;

    @OneToMany (mappedBy = "trabajador")
    private List<Cita> citas;

    @OneToMany (mappedBy = "trabajador")
    private List<Registro> registros;

}
