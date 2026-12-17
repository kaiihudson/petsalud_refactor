package com.duoc.petsalud_backend.security;

import com.duoc.petsalud_backend.entity.Rol;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Centralizes the user-management permission hierarchy:
 * ADMINISTRADOR &gt; GTE_GRAL &gt; GTE_SUCURSAL &gt; staff roles &gt; CLIENTE.
 *
 * <ul>
 *   <li>canCreate: ADMIN creates anyone; GTE_GRAL creates anyone except ADMINISTRADOR;
 *       GTE_SUCURSAL creates only non-GTE users (staff + CLIENTE).</li>
 *   <li>canManage (edit others): caller must be GTE-or-admin and strictly outrank the target.</li>
 *   <li>canDelete: only ADMINISTRADOR/GTE_GRAL, strictly downward. No self-delete.</li>
 * </ul>
 * Self-editing is handled separately by controllers (profile fields only).
 */
@Component
public class RolHierarchy {

    private static final Map<Rol, Integer> RANK = Map.of(
            Rol.ADMINISTRADOR, 0,
            Rol.GTE_GRAL, 1,
            Rol.GTE_SUCURSAL, 2,
            Rol.VETERINARIO, 3,
            Rol.VET_TECNICO, 3,
            Rol.RECEPCIONISTA, 3,
            Rol.INVENTARIO, 3,
            Rol.PELUQUERO, 3,
            Rol.ATENCION_CLIENTE, 3,
            Rol.CLIENTE, 4
    );

    private static final Set<Rol> GTE_ROLES = Set.of(Rol.ADMINISTRADOR, Rol.GTE_GRAL, Rol.GTE_SUCURSAL);

    private static final Set<Rol> STAFF_ROLES = Set.of(
            Rol.VETERINARIO, Rol.VET_TECNICO, Rol.RECEPCIONISTA,
            Rol.INVENTARIO, Rol.PELUQUERO, Rol.ATENCION_CLIENTE);

    public int rank(Rol rol) {
        return RANK.get(rol);
    }

    public boolean canCreate(Rol caller, Rol target) {
        return switch (caller) {
            case ADMINISTRADOR -> true;
            case GTE_GRAL -> target != Rol.ADMINISTRADOR;
            case GTE_SUCURSAL -> rank(target) > rank(Rol.GTE_SUCURSAL);
            default -> false;
        };
    }

    public boolean isGteOrAbove(Rol rol) {
        return GTE_ROLES.contains(rol);
    }

    public boolean isStaff(Rol rol) {
        return STAFF_ROLES.contains(rol);
    }

    public boolean canManage(Rol caller, Rol target) {
        return GTE_ROLES.contains(caller) && rank(caller) < rank(target);
    }

    public boolean canDelete(Rol caller, Rol target) {
        return (caller == Rol.ADMINISTRADOR || caller == Rol.GTE_GRAL)
                && rank(caller) < rank(target);
    }
}
