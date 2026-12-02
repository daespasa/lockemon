# Política de seguridad

## Versiones con soporte

| Versión | Soporte |
| --- | --- |
| 0.1.x | Sí |

## Cómo avisar de una vulnerabilidad

No abras una issue pública. Usa **Security → Report a vulnerability** en este repositorio para enviar un aviso privado al mantenedor. Si no ves esa opción, abre una issue titulada «Seguridad», sin detalles, y pide un canal privado.

Incluye en el aviso:

- qué componente afecta (app, servidor, hooks de PocketBase, despliegue);
- los pasos para reproducirlo y su impacto;
- si lo conoces, una propuesta de arreglo.

Recibirás respuesta en un plazo de 7 días. Cuando el arreglo esté publicado, el aviso se hará público con los créditos que quieras.

## Qué cubre

- La app Android y su manejo de cuentas, sesiones y partidas guardadas.
- Las reglas de acceso, migraciones y hooks del servidor PocketBase.
- La configuración de despliegue en `deploy/`.

Las instancias de servidor que alojen otras personas son responsabilidad de quien las administra.
