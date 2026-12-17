package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Notificacion;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    Page<Notificacion> findByUsuarioIdOrderByCreatedAtDesc(long usuarioId, Pageable pageable);
    boolean existsByUsuarioIdAndTipoAndMensajeContaining(long usuarioId, TipoNotificacion tipo, String fragmento);

    @Modifying
    @Query("UPDATE Notificacion n SET n.leida = true WHERE n.usuario.id = :usuarioId AND n.leida = false")
    int marcarTodasLeidas(@Param("usuarioId") long usuarioId);
}
