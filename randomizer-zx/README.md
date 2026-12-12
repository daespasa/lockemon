# Universal Pokémon Randomizer ZX para Lockemon

Subconjunto del [código fuente de UPR ZX 4.6.1](https://github.com/Ajarmar/universal-pokemon-randomizer-zx/tree/7f00eb866ed35c8fe3963f078b6a2e0979dc2b8c), por Dabomstew y el equipo de UPR ZX. GNU GPL v3. Los archivos conservan sus cabeceras de licencia.

La integración inicial incluye el motor de Gen 3, el lector de ajustes y sus dependencias. Se retiraron el método de la mascota de escritorio, la dependencia del lanzador gráfico y el acceso a configuraciones externas por el directorio de trabajo. Se sustituyeron las comprobaciones de clases de otros juegos por comprobaciones de generación. Lockemon usa los ajustes y parches de Esmeralda en español (BPES revisión 0).

## Extensión a GB, GBC y Nintendo DS

Los manejadores de generaciones 1, 2, 4 y 5, sus tablas y parches, los códecs de texto y los archivos NDS proceden de la misma revisión GPL-3.0 indicada arriba. El ZIP de codeload de esa revisión tiene SHA-256 `7ec3214e6ca7b89dfb8d6a988021f11afc5326e32ce950503c42b9fc40a50ff1`. Se mantienen los créditos de BLZCoder, PPTxt y thenewpoketext. Se han retirado los métodos de imagen de mascota y la salida del proceso desde BLZ. Cada apertura NDS usa un directorio temporal privado con nombres por número de archivo y se libera al terminar. Las ROM se aportan en el dispositivo.

La plantilla de ajustes de Lockemon sigue siendo Emerald (S) para los presets compartidos. ZX adapta sus opciones a los datos del juego antes de randomizar. Las salas de Esmeralda española conservan el protocolo original. Las demás usan la receta v3 con huella de origen.
