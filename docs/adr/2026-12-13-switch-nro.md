# Aislar el primer ejecutor NRO

Propuesta experimental del 13 de diciembre de 2026.

## Contexto
Los juegos comerciales requieren servicios de Horizon y traducción gráfica. Un NRO externo
contiene código arbitrario. Ejecutarlo directamente con los permisos de Lockemon expondría
las partidas y los datos de las salas.

## Decisión
Usar [Unicorn 2.1.4](https://github.com/unicorn-engine/unicorn/tree/2.1.4) en un servicio
aislado solo en la variante experimental ARM64. Pasar una imagen acotada por Binder y
devolver texto acotado. Separar permisos de código, datos y pila. Limitar tiempo e instrucciones.

## Alternativas
[Strato](https://github.com/strato-emu/strato) incorpora Vulkan y ejecución nativa.
Integrarlo requiere resolver su acceso al sistema de archivos y aislar esa ejecución
antes de admitir entradas arbitrarias. Se mantiene la opción de emulador externo.

## Consecuencias
Podemos probar el formato y las llamadas de consola sin credenciales. Falta el entorno de
un juego, incluidos IPC, gráficos, audio y entrada. Revisar licencia y fuentes correspondientes
antes de distribuir el núcleo. El diagnóstico de Vulkan no acredita renderizado de Switch.

## Comprobación en Android 17

El CPH2797 denegó al UID aislado la lectura y escritura de `mali0`. La prueba de
sincronización se ejecuta en una biblioteca gráfica independiente en Lockemon, sin
parámetros ni acceso a bytes invitados. El NRO sigue en el servicio aislado. La vuelta
por Binder solo admite estado y hasta 1024 bytes, sin deserializar objetos. El futuro
renderizador necesitará un protocolo validado para los comandos de dibujo.
