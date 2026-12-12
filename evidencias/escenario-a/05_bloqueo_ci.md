# Evidencia de rechazo de contrato incompatible

PR: https://github.com/PabloSDQ-droid/LOGISTPULSE-Proyecto-Final-DSM/pull/25
Commit incompatible: d1975638b65ee9fd2650ea576dcc82eba5058991
Ejecucion: https://github.com/PabloSDQ-droid/LOGISTPULSE-Proyecto-Final-DSM/actions/runs/48907072965

Resultado observado: job contratos fallido, codigo de salida 1.
Motivo: eliminacion del campo robot de order-dispatched.v1.json.
El esquema se restaura despues de documentar el rechazo.
