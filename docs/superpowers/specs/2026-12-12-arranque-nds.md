# Arranque de DS con cartuchos compactos

## Evidencia y alcance

En Android 10 x86_64 con 4 GiB, Negra 2 original arranca con 512 MiB. La salida compacta de ZX de 288 431 164 bytes provoca una salida nativa con señal 11 al iniciar. El mismo contenido extendido con ceros a 512 MiB llega al juego. Con 2 GiB Android termina el proceso por presión de memoria al cargar el original. Recortar el original también reproduce la señal 11.

## Criterios

1. Mantener intactos el archivo que identifica la sala, su huella, la semilla y el nombre del guardado. Preparar solo para melonDS una vista temporal del archivo compacto en almacenamiento privado, con relleno cero hasta la siguiente potencia de dos. No duplicar imágenes de tamaño completo. Acotar a 512 MiB y copiar en bloques. Limpiar al salir, cancelar o fallar.
2. En la variante de 512 MiB comprobar antes de cargar si hay margen para las tres copias observadas del cartucho más la reserva del sistema. Con memoria insuficiente mostrar un aviso que permita salir. No cambiar GBA ni GB.
3. Probar límites, relleno, cancelación, falta de memoria y limpieza. En Android comprobar el arranque de la misma variante de Negra 2, la detección de SRAM, pausa y reanudación. Comparar el original y la copia de ZX antes y después. Mantener el rechazo de revisiones desconocidas.

## Revisión

Se descarta recortar ROM comerciales y cambiar la salida persistida de ZX. La reducción de copias dentro de los núcleos requiere una revisión nativa independiente. La estimación de RAM no garantiza disponibilidad durante toda la sesión.
