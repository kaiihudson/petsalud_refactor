package com.duoc.petsalud_backend.dto.request;

import com.duoc.petsalud_backend.entity.Rol;

public record UsuarioCreateRequest(
        String email,
        Rol rol,
        String password,
        String nombre,
        String apellido,
        String telefono,
        String direccion
) {
}
