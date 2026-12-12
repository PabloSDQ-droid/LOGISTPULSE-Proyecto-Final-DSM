# Resultados simulados

SIMULACION CON SUPUESTOS. Los ahorros no son datos reales de LOGISTPULSE.

### Cadena - normal  (20 días simulados, semilla 1)

| Paso | Falta de producto | Error de empaque | Fallidos de despacho | **Fallidos totales** | SLA a tiempo | Cajas/pedido (llenado) | Cobertura (días) | Horas-persona/día | Costo/día (USD) | Ahorro/mes vs manual |
|---|---|---|---|---|---|---|---|---|---|---|
| 0 · todo manual | 12.0 % | 2.3 % | 16.7 % | **31.0 %** | 84.8 % | 1.62 (68 %) | 2.5 | 5.0 | 166 | +0 |
| 1 · + reposición con punto de pedido | 0.2 % | 3.0 % | 22.0 % | **25.2 %** | 96.0 % | 1.65 (69 %) | 3.7 | 5.7 | 156 | +214 |
| 2 · + packing optimizado | 0.2 % | 1.0 % | 23.5 % | **24.7 %** | 96.3 % | 1.64 (69 %) | 3.7 | 3.8 | 145 | +448 |
| 3 · + despacho optimizado | 0.2 % | 1.0 % | 0.5 % | **1.7 %** | 99.7 % | 1.64 (69 %) | 3.7 | 2.3 | 83 | +1,811 |

Costo/día por componente (USD): movimiento 20.6 · retrabajo 0.9 · penalidad_sla 0.4 · personal_planificacion 3.5 · inventario 16.5 · compras 13.8 · empaque 26.8 · reposicion_personal 0.3 · quiebres 0.4  (último paso)

### Autonomia - normal  (20 días simulados, semilla 1)

| Caso | Despachos fallidos | SLA a tiempo | SLA corporativo | Aprobaciones/día | Viajes sin aprobar | Horas-persona/día | Costo/día (USD) | Ahorro/mes vs manual |
|---|---|---|---|---|---|---|---|---|
| manual_fifo | 19.17 % | 98.2 % | 93.0 % | 0.0 | 0 % | 2.00 | 77 | +0 |
| sistema_plazo · nivel 1 | 0.33 % | 99.7 % | 98.6 % | 13.6 | 0 % | 1.13 | 30 | +1,032 |
| sistema_plazo · nivel 2 | 0.50 % | 99.7 % | 98.6 % | 7.7 | 43 % | 0.84 | 28 | +1,078 |

### Cadena - manual_sin_errores  (20 días simulados, semilla 1)

| Paso | Falta de producto | Error de empaque | Fallidos de despacho | **Fallidos totales** | SLA a tiempo | Cajas/pedido (llenado) | Cobertura (días) | Horas-persona/día | Costo/día (USD) | Ahorro/mes vs manual |
|---|---|---|---|---|---|---|---|---|---|---|
| 0 · todo manual | 12.0 % | 2.3 % | 0.0 % | **14.3 %** | 87.0 % | 1.62 (68 %) | 2.5 | 5.0 | 131 | +0 |
| 1 · + reposición con punto de pedido | 0.2 % | 3.0 % | 0.0 % | **3.2 %** | 98.2 % | 1.65 (69 %) | 3.7 | 5.7 | 111 | +439 |
| 2 · + packing optimizado | 0.2 % | 1.0 % | 0.0 % | **1.2 %** | 99.2 % | 1.64 (69 %) | 3.7 | 3.8 | 97 | +744 |
| 3 · + despacho optimizado | 0.2 % | 1.0 % | 0.5 % | **1.7 %** | 99.7 % | 1.64 (69 %) | 3.7 | 2.3 | 83 | +1,045 |

Costo/día por componente (USD): movimiento 20.6 · retrabajo 0.9 · penalidad_sla 0.4 · personal_planificacion 3.5 · inventario 16.5 · compras 13.8 · empaque 26.8 · reposicion_personal 0.3 · quiebres 0.4  (último paso)

### Autonomia - manual_sin_errores  (20 días simulados, semilla 1)

| Caso | Despachos fallidos | SLA a tiempo | SLA corporativo | Aprobaciones/día | Viajes sin aprobar | Horas-persona/día | Costo/día (USD) | Ahorro/mes vs manual |
|---|---|---|---|---|---|---|---|---|
| manual_fifo | 0.00 % | 99.8 % | 99.3 % | 0.0 | 0 % | 2.00 | 38 | +0 |
| sistema_plazo · nivel 1 | 0.33 % | 99.7 % | 98.6 % | 13.6 | 0 % | 1.13 | 30 | +174 |
| sistema_plazo · nivel 2 | 0.50 % | 99.7 % | 98.6 % | 7.7 | 43 % | 0.84 | 28 | +220 |
