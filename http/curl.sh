#!/usr/bin/env bash
# Los mismos requests con curl (-i muestra status y headers)
# data.sql carga 3 turnos de ejemplo (ids 1, 2 y 3) para el 4 y 5 de marzo de 2030
# (son feriados de Carnaval en AR: no se puede reservar ni mover un turno a esas fechas).
BASE=http://localhost:8080

curl -i "$BASE/hola?nombre=Bootcamp"

# Alta (201) y errores: 409 mismo horario que el anterior, 400 domingo, 422 feriado
curl -i -X POST "$BASE/api/turnos" \
  -H "Content-Type: application/json" \
  -d '{"cliente":"Ana Pérez","servicio":"Corte de pelo","fechaHora":"2030-03-12T10:30:00"}'
curl -i -X POST "$BASE/api/turnos" \
  -H "Content-Type: application/json" \
  -d '{"cliente":"Carla Gómez","servicio":"Color","fechaHora":"2030-03-12T10:30:00"}'
curl -i -X POST "$BASE/api/turnos" \
  -H "Content-Type: application/json" \
  -d '{"cliente":"Ana Pérez","servicio":"Corte de pelo","fechaHora":"2030-03-10T10:30:00"}'
curl -i -X POST "$BASE/api/turnos" \
  -H "Content-Type: application/json" \
  -d '{"cliente":"Ana Pérez","servicio":"Corte de pelo","fechaHora":"2030-12-25T10:30:00"}'

# v1 (por defecto)
curl -i "$BASE/api/turnos"
curl -i "$BASE/api/turnos?estado=PENDIENTE&cliente=ana"
curl -i "$BASE/api/turnos/1"
curl -i "$BASE/api/turnos/999"

# v2 y v3 (paginado)
curl -i "$BASE/api/turnos/1" -H "API-Version: 2.0"
curl -i "$BASE/api/turnos?page=0&size=2&sort=fechaHora,desc" -H "API-Version: 3.0"

# Agenda y feriados
curl -i "$BASE/api/turnos/agenda?fecha=2030-03-04"
curl -i "$BASE/api/calendario/feriados?anio=2030"

# Modificaciones
curl -i -X PUT "$BASE/api/turnos/1" \
  -H "Content-Type: application/json" \
  -d '{"cliente":"Ana Pérez","servicio":"Corte y color","fechaHora":"2030-03-14T11:00:00"}'
curl -i -X PATCH "$BASE/api/turnos/2/cancelar"
curl -i -X PATCH "$BASE/api/turnos/2/cancelar"   # 409
curl -i -X DELETE "$BASE/api/turnos/3"
