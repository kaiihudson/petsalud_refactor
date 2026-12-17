# Endpoint matrix (implemented)

All endpoints require a valid JWT except `/api/auth/**` and swagger. Roles use `ROLE_<Rol>` authorities; fine-grained target checks via `RolHierarchy` (rank: ADMINISTRADOR=0 > GTE_GRAL=1 > GTE_SUCURSAL=2 > staff=3 > CLIENTE=4). All body-returning endpoints wrap payloads in HATEOAS `EntityModel` with a `self` link (content fields serialize at top level + `_links`). Live spec: `/v3/api-docs` (springdoc).

| Method & path | Roles (@PreAuthorize) | Extra rule | Body → Response |
|---|---|---|---|
| `POST /api/auth/login` | permitAll | — | `LoginRequest` → `LoginResponse` (JWT) |
| `POST /api/auth/register` | permitAll | always creates CLIENTE; 409 dup email | `RegisterRequest` → `UsuarioResponse` |
| `GET /api/usuarios` | GTE_GRAL, GTE_SUCURSAL, ADMINISTRADOR | base roles only (excl. Trabajador/Gerente) | — → `CollectionModel<UsuarioResponse>` |
| `GET /api/usuarios/{id}` | any authenticated | self or `canManage`; subtype → 400 | — → `EntityModel<UsuarioResponse>` |
| `POST /api/usuarios` | GTE_GRAL, GTE_SUCURSAL, ADMINISTRADOR | `canCreate`; rol ∈ {ADMIN, GTE_GRAL, CLIENTE}; 409 dup email | `UsuarioCreateRequest` → `UsuarioResponse` (201) |
| `PUT /api/usuarios/{id}` | any authenticated | self-edit = profile fields only; else `canManage` (strictly higher rank) | `UsuarioUpdateRequest` → `UsuarioResponse` |
| `DELETE /api/usuarios/{id}` | ADMINISTRADOR, GTE_GRAL | `canDelete` (strictly downward, no self); soft delete | — → 204 |
| `POST /api/trabajadores` | GTE_GRAL, GTE_SUCURSAL, ADMINISTRADOR | `canCreate`; rol ∈ staff set; 409 dup email | `TrabajadorCreateRequest` → `TrabajadorResponse` (201) |
| `PUT /api/trabajadores/{id}` | any authenticated | self-edit skips turno; else `canManage` | `TrabajadorUpdateRequest` → `TrabajadorResponse` |
| `DELETE /api/trabajadores/{id}` | ADMINISTRADOR, GTE_GRAL | `canDelete`; soft delete | — → 204 |
| `GET /api/gerentes` | GTE_GRAL, ADMINISTRADOR | — | — → `CollectionModel<GerenteResponse>` |
| `GET /api/gerentes/{id}` | any authenticated | self or `canManage` | — → `EntityModel<GerenteResponse>` |
| `POST /api/gerentes` | GTE_GRAL, ADMINISTRADOR | `canCreate`; rol = GTE_SUCURSAL; 409 dup email | `GerenteCreateRequest` → `GerenteResponse` (201) |
| `PUT /api/gerentes/{id}` | any authenticated | self-edit skips sucursal; else `canManage` | `GerenteUpdateRequest` → `GerenteResponse` |
| `DELETE /api/gerentes/{id}` | ADMINISTRADOR, GTE_GRAL | `canDelete`; soft delete | — → 204 |
| `GET /api/mascotas` | any authenticated | GTE+ and pet staff (VET, VET_TECNICO, PELUQUERO, ATENCION_CLIENTE) → all; others → own | — → `CollectionModel<MascotaResponse>` |
| `GET /api/mascotas/{id}` | any authenticated | owner, pet staff or GTE+ | — → `EntityModel<MascotaResponse>` |
| `POST /api/mascotas` | any authenticated | propietario = caller (transparent); 400 missing nombre/especie | `MascotaRequest` → `MascotaResponse` (201) |
| `PUT /api/mascotas/{id}` | any authenticated | owner, pet staff or GTE+ | `MascotaRequest` → `MascotaResponse` |
| `DELETE /api/mascotas/{id}` | ADMINISTRADOR | soft delete (`activo=false`); hidden from all queries | — → 204 |
| `GET /api/citas` | any authenticated | GTE+/RECEPCIONISTA → all; other staff → assigned (`trabajador=caller`); CLIENTE → own pets' citas | — → `CollectionModel<CitaResponse>` |
| `GET /api/citas/estado/{estado}` | any authenticated | same scoping | — → `CollectionModel<CitaResponse>` |
| `GET /api/citas/rango?desde&hasta` | any authenticated | same scoping; ISO LocalDateTime, both required | — → `CollectionModel<CitaResponse>` |
| `GET /api/citas/disponibilidad?tipo&horario` | any authenticated | active workers with valid rol for `tipo`, inside turno, no overlapping cita (30-min slots); CANCELADA doesn't block | — → `CollectionModel<TrabajadorResponse>` |
| `GET /api/citas/mascota/{mascotaId}` | any authenticated | same scoping | — → `CollectionModel<CitaResponse>` |
| `GET /api/citas/trabajador/{trabajadorId}` | any authenticated | same scoping | — → `CollectionModel<CitaResponse>` |
| `GET /api/citas/{id}` | any authenticated | GTE+/RECEPCIONISTA, pet owner, or assigned trabajador | — → `EntityModel<CitaResponse>` |
| `PUT /api/citas/{id}` | any authenticated | GTE+/RECEPCIONISTA or assigned trabajador (not owner) | `CitaUpdateRequest` → `CitaResponse` |
| `PATCH /api/citas/{id}/estado` | any authenticated | GTE+/RECEPCIONISTA/assigned → any valid transition; owner → CANCELADA only | `CitaEstadoRequest` → `CitaResponse` |
| `DELETE /api/citas/{id}` | any authenticated | **cancel, not delete**: AGENDADA/CONFIRMADA → CANCELADA, else 409; owner/assigned/GTE+/RECEPCIONISTA | — → 204 |
| `POST /api/citas` | any authenticated except INVENTARIO | CLIENTE → own pets only; staff+GTE → any pet | `CitaCreateRequest` → `CitaResponse` (201) |
| `GET /api/registros` | any authenticated | VET/VET_TECNICO → own (`trabajador=caller`); CLIENTE → own pets'; **all other roles → 403** | — → `CollectionModel<RegistroResponse>` |
| `GET /api/registros/cita/{citaId}` | any authenticated | assigned clinical staff or pet owner; else 403 | — → `EntityModel<RegistroResponse>` |
| `GET /api/registros/mascota/{mascotaId}` | any authenticated | VET/VET_TECNICO → own filtered; CLIENTE → own pets'; else 403 | — → `CollectionModel<RegistroResponse>` |
| `GET /api/registros/trabajador/{trabajadorId}` | any authenticated | VET/VET_TECNICO → self only; CLIENTE → own pets' filtered; else 403 | — → `CollectionModel<RegistroResponse>` |
| `GET /api/registros/{id}` | any authenticated | assigned clinical staff or pet owner; else 403 | — → `EntityModel<RegistroResponse>` |
| `POST /api/registros` | assigned VET/VET_TECNICO only | cita must be CONFIRMADA (else 409); GTE+ → 403; mascota/trabajador derived from cita | `RegistroRequest` → `RegistroResponse` (201) |
| `PUT /api/registros/{id}` | assigned VET/VET_TECNICO only | updates diagnostico/prognosis/proximaConsulta only; GTE+ → 403 | `RegistroRequest` → `RegistroResponse` |
| `GET /api/vacunas` | any authenticated | VET/VET_TECNICO → all; CLIENTE → own pets'; else 403 | — → `CollectionModel<VacunaResponse>` |
| `GET /api/vacunas/mascota/{mascotaId}` | any authenticated | VET/VET_TECNICO → all of pet; CLIENTE → own pets only; else 403 | — → `CollectionModel<VacunaResponse>` |
| `GET /api/vacunas/{id}` | any authenticated | VET/VET_TECNICO or pet owner; else 403 | — → `EntityModel<VacunaResponse>` |
| `POST /api/vacunas` | VET/VET_TECNICO only | cita must exist; mascota derived from cita | `VacunaRequest` → `VacunaResponse` (201) |
| `PUT /api/vacunas/{id}` | VET/VET_TECNICO only | updates nombre/fechas | `VacunaRequest` → `VacunaResponse` |
| `GET /api/tratamientos` | any authenticated | VET/VET_TECNICO → all; CLIENTE → own pets'; else 403 | — → `CollectionModel<TratamientoResponse>` |
| `GET /api/tratamientos/mascota/{mascotaId}` | any authenticated | VET/VET_TECNICO → all of pet; CLIENTE → own pets only; else 403 | — → `CollectionModel<TratamientoResponse>` |
| `GET /api/tratamientos/{id}` | any authenticated | VET/VET_TECNICO or pet owner; else 403 | — → `EntityModel<TratamientoResponse>` |
| `POST /api/tratamientos` | VET/VET_TECNICO only | cita must exist; mascota derived from cita | `TratamientoRequest` → `TratamientoResponse` (201) |
| `PUT /api/tratamientos/{id}` | VET/VET_TECNICO only | updates descripcion/fechas | `TratamientoRequest` → `TratamientoResponse` |
| `GET /api/examenes` | any authenticated | VET/VET_TECNICO → all; CLIENTE → own pets'; else 403 | — → `CollectionModel<ExamenLaboratorioResponse>` |
| `GET /api/examenes/mascota/{mascotaId}` | any authenticated | VET/VET_TECNICO → all of pet; CLIENTE → own pets only; else 403 | — → `CollectionModel<ExamenLaboratorioResponse>` |
| `GET /api/examenes/{id}` | any authenticated | VET/VET_TECNICO or pet owner; else 403 | — → `EntityModel<ExamenLaboratorioResponse>` |
| `POST /api/examenes` | VET/VET_TECNICO only | cita must exist; mascota derived from cita | `ExamenLaboratorioRequest` → `ExamenLaboratorioResponse` (201) |
| `PUT /api/examenes/{id}` | VET/VET_TECNICO only | updates tipo/resultado/fecha | `ExamenLaboratorioRequest` → `ExamenLaboratorioResponse` |
| `GET /api/ventas` | any authenticated | staff+GTE → all; CLIENTE → own | — → `CollectionModel<VentaResponse>` |
| `GET /api/ventas/cliente/{clienteId}` | any authenticated | staff+GTE or self | — → `CollectionModel<VentaResponse>` |
| `GET /api/ventas/registro/{registroId}` | staff+GTE | — | — → `CollectionModel<VentaResponse>` |
| `GET /api/ventas/{id}` | any authenticated | staff+GTE or owning cliente | — → `EntityModel<VentaResponse>` |
| `POST /api/ventas` | staff except INVENTARIO, or GTE+ | ≥1 detalle; decrements producto stock (409 insufficient); registro optional; precioUnitario defaults to producto.precio | `VentaRequest` → `VentaResponse` (201) |
| `GET /api/productos` | staff+GTE | filters: `categoria`, `sucursalId`, `proveedorId` | — → `CollectionModel<ProductoResponse>` |
| `GET /api/productos/{id}` | staff+GTE | — | — → `EntityModel<ProductoResponse>` |
| `POST /api/productos` | INVENTARIO, GTE_SUCURSAL, GTE_GRAL, ADMIN | — | `ProductoRequest` → `ProductoResponse` (201) |
| `PUT /api/productos/{id}` | INVENTARIO, GTE_SUCURSAL, GTE_GRAL, ADMIN | — | `ProductoRequest` → `ProductoResponse` |
| `DELETE /api/productos/{id}` | GTE_GRAL, ADMIN | 409 if has DetalleVenta | — → 204 |
| `GET /api/proveedores` | any authenticated | — | — → `CollectionModel<ProveedorResponse>` |
| `GET /api/proveedores/{id}` | any authenticated | — | — → `EntityModel<ProveedorResponse>` |
| `POST /api/proveedores` | GTE_SUCURSAL+ | — | `ProveedorRequest` → `ProveedorResponse` (201) |
| `PUT /api/proveedores/{id}` | GTE_SUCURSAL+ | — | `ProveedorRequest` → `ProveedorResponse` |
| `DELETE /api/proveedores/{id}` | GTE_SUCURSAL+ | 409 if has productos | — → 204 |
| `GET /api/sucursales` | any authenticated | — | — → `CollectionModel<SucursalResponse>` |
| `GET /api/sucursales/{id}` | any authenticated | — | — → `EntityModel<SucursalResponse>` |
| `POST /api/sucursales` | GTE_GRAL, ADMIN | — | `SucursalRequest` → `SucursalResponse` (201) |
| `PUT /api/sucursales/{id}` | GTE_GRAL, ADMIN | — | `SucursalRequest` → `SucursalResponse` |
| `DELETE /api/sucursales/{id}` | GTE_GRAL, ADMIN | 409 if has productos or gerentes | — → 204 |
| `GET /api/notificaciones?page&size` | any authenticated | own only, newest first; `page` 0-based, `size` default 20 → `PagedModel` | — → `PagedModel<EntityModel<NotificacionResponse>>` |
| `PATCH /api/notificaciones/leidas` | any authenticated | marks all own unread as read | — → 204 |
| `PATCH /api/notificaciones/{id}/leida` | any authenticated | recipient only (else 404) | — → `EntityModel<NotificacionResponse>` |
| `POST /api/notificaciones/masiva` | GTE+, RECEPCIONISTA, ATENCION_CLIENTE | PROMOCION to all active CLIENTEs; blank mensaje → 400 | `NotificacionMasivaRequest` → `{enviados: n}` |
| `GET /api/reportes/ventas` | GTE+ | `desde`/`hasta` optional (default last 30d, hasta exclusive) | — → `ReporteVentasResponse` |
| `GET /api/reportes/ventas/top-productos` | GTE+ | `limite` default 10 | — → `List<ReporteProductoTopResponse>` |
| `GET /api/reportes/citas` | GTE+ | counts by estado + tipo_servicio | — → `ReporteCitasResponse` |
| `GET /api/reportes/stock` | GTE+ or INVENTARIO | productos con stock <= stockMinimo | — → `List<ReporteStockResponse>` |
| `GET /api/reportes/clinico` | GTE+ | vacunas + controles próximos 30d | — → `ReporteClinicoResponse` |

Notes:

- The newer controllers (Registro, Venta, Producto, Proveedor, Sucursal, Reporte, Notificacion) use manual role checks (`ResponseStatusException` 403) instead of `@PreAuthorize` for their fine-grained gates — same pattern as `CitaController`.
- `@WebMvcTest` slices don't load `SecurityConfig`, so `@PreAuthorize` is inactive unless the test imports it — controller tests `@Import({RolHierarchy.class, SecurityConfig.class})` + mock `JwtUtils`/`UserDetailsService`, making method security real. `@PreAuthorize` denials surface as `ServletException`→`AuthorizationDeniedException` (no filter chain with `addFilters=false`), asserted via `assertThatThrownBy(...).hasCauseInstanceOf(...)`.
