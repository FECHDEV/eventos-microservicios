# Estado del proyecto

Resumen para responder preguntas sobre el proyecto desde una sesión que no
tiene la carpeta local. Al 21/12/2026.

## Qué está terminado

- **El sistema:** las 28 historias del `docs/scrum/product-backlog.md` están
  Hechas: 156 puntos en 6 sprints (128 del plan, 13 de la predefensa y 15 de
  la defensa: HU-26, HU-27 y HU-28, 5 cada una). El resultado de cada sprint, con pruebas y
  fechas, está en `docs/scrum/sprints.md`.
- **El despliegue:** probado en un VPS con `scripts/subir-al-vps.sh`, con una
  compra real, validación de entradas y envío de reportes por correo.
- **La documentación final** (HU-23, Sprint 5): un Word y un PDF de 202
  páginas, actualizados el 19/12 con el Sprint 6 (HU-26 y HU-27), el 20/12 con los modelos de datos
  revisados y el 21/12 con HU-28 (CU-16, RF-66 a RF-70, diagramas, capturas y `lugar.imagen` en los
  modelos de datos). **No está en este repositorio** (ver
  abajo).

## Después de la predefensa (25/11/2026)

- **HU-24, roles del personal:** cinco roles fijos (Administrador, Organizador de eventos, Contador,
  Control de acceso y Cliente, que ya no se muestra como rol del personal). El Administrador da de
  alta al personal. Detalle en `docs/decisiones.md` → «Roles del personal».
- **HU-25, datos de demostración:** `scripts/datos-de-demostracion.sh [DIA]` llena el sistema como
  si una empresa ya lo usara; `scripts/cuentas-de-prueba.sh` deja una cuenta de prueba por rol
  (correos del tipo `nombre.apellido.NN@dominio`) con su buzón.
- El documento final ya los incluye: en el Sprint 5 están las dos historias nuevas, los requisitos
  RF-59 y RF-60, la tabla «Roles del sistema», los casos de uso con los roles nuevos, los diagramas
  de clases y de secuencia del alta de personal y las capturas de cada rol.

## Después de la defensa (02/12/2026)

- **Observación:** de las tablas `evento` y `usuario` se pueden sacar otras tablas. Se atendió en el
  Sprint 6, para la entrega del **21/12/2026**.
- **HU-26:** `evento` suma `lugar`, `categoria_evento` y `postergacion`, y pierde `fecha_original`.
- **HU-27:** `usuario` se separa en `usuario`, `cliente`, `personal` y `rol`, con el mismo
  `id_usuario`. Reemplaza la decisión de la tabla única.
- Las dos están mergeadas en `main` (#25 y #26), con 6 tablas nuevas: el sistema pasa de 10 a 16. Detalle en
  `docs/decisiones.md` y en `docs/scrum/sprints.md` → Sprint 6.
- El documento final ya las incluye (19/12): el Sprint 6 con los RF-61 a RF-65, el diagrama de clases,
  dos de secuencia, capturas y gráficos, y el diseño de datos de los artefactos con las 16 tablas, armado
  desde el esquema real de MySQL. Una base existente no sirve: `seguridad_db` y `eventos_db` se crean de
  cero (pasos abajo).

## La documentación final

Está fuera del repositorio, en la carpeta `documentacion/` (en `.gitignore`)
de la computadora del usuario. Sigue la guía Scrum de la materia:

- **Parte I, perfil:** problema, objetivos, alcance, cuatro justificaciones
  (técnica, social, teórica y metodológica), herramientas.
- **Parte II, desarrollo con Scrum:** Sprint 0 (product backlog, roles,
  definición de hecho, herramientas) y Sprints 1 a 6. Cada sprint tiene
  objetivo, backlog, registro diario, scrumboards inicial, intermedio y final,
  diagramas (clases, secuencia, estados), capturas de pantalla, pruebas,
  burndown, revisión y retrospectiva.
- **Artefactos:** product backlog final, componentes, paquetes, modelos de
  datos conceptual, lógico y físico, despliegue, burndown y burnup del
  proyecto.
- Conclusiones, recomendaciones, bibliografía en APA 7 (13 referencias, todas
  citadas en el texto) y anexos (estructura del repositorio, criterios EARS de
  ejemplo).

Decisiones tomadas para el documento:

- Imita el formato del Word del proyecto anterior: este proyecto es la
  «versión 2», que toma como base el sistema en capas (monolito).
- Sin agradecimientos, dedicatoria ni capítulo de la organización: la empresa
  es una empresa de eventos genérica.
- Plan de sprints: S1 30/10–05/11, S2 06/11–11/11, S3 12/11–18/11,
  S4 19/11–25/11, S5 26/11–02/12. El registro diario y los burndown usan el
  trabajo real del historial de git, sin registros inventados.
- Puntos por sprint: S1 41, S2 32, S3 18, S4 29, S5 8, S6 10.
- Diagramas escritos en PlantUML, salvo los tres modelos de datos, que salen de
  `diagramas/artefactos/bd.py` y `bd_conceptual.py` en el formato de cuadros azules; capturas tomadas de un entorno aparte con el
  simulador de pago y cuentas ficticias.

El documento se genera en Windows con `documentacion/generador-perfil/generar.sh`
(arma el docx con Python y lo termina con Word por COM), así que solo se puede
regenerar en la computadora del usuario.

## Entrega de las observaciones: 21/12/2026

Se presenta en local, sin VPS. Las bases viejas no sirven (no hay migraciones),
así que en la computadora del usuario:

1. `git checkout main; git pull`.
2. `docker compose --profile correo down` y borrar solo los volúmenes de MySQL y
   de imágenes (`docker volume ls`; por ejemplo
   `docker volume rm eventosmicroservicios_datos-mysql eventosmicroservicios_imagenes-eventos`).
3. `docker compose --profile correo up -d --build`.
4. En Git Bash, `bash scripts/datos-de-demostracion.sh`: crea las cuentas de
   prueba por rol y los datos de demostración. Probado el 19/12 contra la base
   nueva: 69 cuentas (61 clientes y 8 del personal, ninguna en las dos tablas),
   12 eventos con lugar y categoría, 593 compras y una postergación.
5. Hecho el 19/12: bases nuevas con los datos de demostración, el documento con el
   Sprint 6 y los correos probados (prueba de punta a punta con 42 comprobaciones).

## Defensa: 02/12/2026 (realizada)

- No habrá diapositivas.
- **El día antes:** crear un VPS nuevo con `scripts/subir-al-vps.sh` (cada VPS
  tiene otra IP), cargar los datos de demostración con el día de la defensa y
  hacer una compra de prueba para confirmar pago y correos.
- **En la demo:** el pago es real, así que se usan entradas de Bs 0,10. Orden
  sugerido: compra con QR, correo con las entradas, validación con el celular,
  reporte y devolución.
- **Al terminar:** destruir el VPS, que se cobra por hora.

## Cuidados

- Las pruebas con el proveedor de pago cobran dinero real. No pagar deudas
  pendientes que hayan quedado de pruebas anteriores.
- Nunca escribir IPs, contraseñas ni claves en este repositorio, que es
  público.
