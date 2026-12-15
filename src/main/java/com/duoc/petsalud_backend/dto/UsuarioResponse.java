package com.duoc.petsalud_backend.dto;

import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;

import java.time.LocalDateTime;

public record UsuarioResponse(
        long id,
        String email,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        Rol rol,
        boolean activo,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static UsuarioResponse from(Usuario u) {
        return new UsuarioResponse(
                u.getId(), u.getEmail(), u.getNombre(), u.getApellido(),
                u.getTelefono(), u.getDireccion(), u.getRol(), u.isActivo(),
                u.getCreatedAt(), u.getUpdatedAt());
    }
}
