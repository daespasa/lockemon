# Editor, compatibilidad y beta

## E1 · Personalizar la consola

En PAUSA → PERSONALIZAR el juego sigue detenido. El jugador mueve con el dedo la pantalla, la cruceta o cada tecla. También puede seleccionar cada elemento por nombre, moverlo por pasos, agrandarlo y ajustar la transparencia de las teclas. La pantalla mantiene su proporción. Pausa siempre queda visible. Una barra desplazable se puede colocar en ambos extremos. El editor permite deshacer, rehacer, descartar y restaurar el diseño de fábrica.

Cada combinación de consola y orientación guarda perfiles locales independientes. Las coordenadas se ajustan al espacio útil, incluidas barras y asistente. Los diseños clásicos conservan los controles originales. Los perfiles permiten controles superpuestos, zurdos, fondo, estilo, cuadrícula y modo mando. Al exportar se incluyen solo ajustes geométricos y visuales. Rechazar datos no finitos, enormes o de otra consola. Una configuración dañada se recupera con el diseño inicial.

Pruebas de geometría, pulsaciones simultáneas, persistencia, recuperación y recorrido Compose. Comprobar manualmente rotación y llegada de pulsaciones al núcleo. La misma vista nativa debe seguir montada durante la edición.

## E2 · Pantallas DS y preferencias

Configurar apiladas, invertidas, laterales y pantalla única. El lápiz se activa únicamente en la región táctil. Verificar los extremos de cada transformación y el cambio en ejecución. La composición libre de dos superficies requiere validar la salida gráfica de melonDS. Mantener el audio a 2× solo bajo petición.

## G · Ediciones y aleatorización

Por cada generación, comprobar importación local por huella y edición, arranque, guardado, restauración, equipo, cajas, reglas, edición de premios, duelos y sala de dos jugadores. Exigir reproducción con la misma semilla y variante, separación de semillas individuales y rechazo de ROM ajena, sin modificar el original. No distribuir ROM, BIOS, partidas ni claves.

1. G3 amplía ZX a las variantes GBA verificadas por el catálogo y el motor. Guardar la huella de origen en una receta v3. Validar edición y huella contra el catálogo del servidor, rechazar la salida idéntica al original y comprobar la capacidad zxSources antes de añadir miembros por código o mundo. Adaptar los ajustes al juego tras cargarlo. Conservar salas y resultados v1/v2. Probar alta, unión, reapertura y rechazo en Android y servidor.
2. G4 y G5 requieren lectores y escritores de ROM DS con memoria acotada, pruebas de integridad, reparto de semillas y exclusión de hacks sin perfil.
3. G1 y G2 requieren validar GB/GBC con mGBA, nuevos catálogos, guardados y reglas por generación.
4. G6 y G7 requieren núcleo y formatos 3DS. Separar las ediciones de Switch. G8 y G9 requieren integración compatible con cada formato y pruebas con copias del jugador. Evaluar por separado cada familia antes de habilitarla.

## W · Landing

Distinguir disponibilidad en la beta publicada de las novedades en pruebas locales. Mostrar limitaciones por consola y randomizador. Verificar enlaces, teclado, móvil y escritorio en Playwright. Sin publicación ni despliegue.

## Revisión previa

El editor comparte cálculo entre dibujo y toque. El diseño de fábrica no depende de migraciones. Se descarta almacenar píxeles absolutos o introducir una segunda sesión de emulación. La selección de perfiles debe ser reversible y no cambiar datos de sala. Para G se valida el original antes de ejecutar el motor y se conserva la identidad de la receta al reabrir. Una entrada en el catálogo por sí sola no acredita compatibilidad.

## G3–5 · Reapertura y recuperación de espacio

La segunda apertura de una receta individual con copia íntegra debe ejecutar ZX cero veces. Una copia dañada o perdida obliga a regenerar. El índice local vincula jugador, sala, semilla derivada y receta. Validar formato, tamaño y digest antes de confiar en una entrada. Mantener el rechazo de origen igual a destino en v3 y permitir reabrir v2 cuando ZX no generaba diferencias. Se cuentan ejecuciones con una salida sintética, sin estimar el tiempo de una ROM comercial. La limpieza se limita a temporales propios del proceso anterior.

## E3 · Joystick táctil

Al pulsar la palanca, reservar ese dedo hasta soltarlo. Seguir su dirección fuera del círculo, limitar el desplazamiento del pomo y permitir A/B o lápiz con otro dedo. Centrar y liberar al cancelar. Mantener zona muerta y diagonales de la cruceta, etiquetas direccionales en español y velocidad actual accesible. Verificar con eventos táctiles, incluida la salida del control.

## E4 · Distribución de DS tras cambiar de modo

En la prueba de Negra 2 con las pantallas invertidas a 320 × 640, la opción centraba la superficie sobre los controles. Usar el espacio de pantalla de fábrica para las seis disposiciones, mantener la proporción y respetar los desplazamientos y el zoom posteriores del jugador. Reconocer el centrado automático de la primera versión en perfiles invertidos. Verificar límites en vertical y horizontal, inversión sin solapamiento y maximización explícita.
