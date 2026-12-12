# Universal Pokémon Randomizer ZX para Lockemon

Subconjunto del [código fuente de UPR ZX 4.6.1](https://github.com/Ajarmar/universal-pokemon-randomizer-zx/tree/7f00eb866ed35c8fe3963f078b6a2e0979dc2b8c), por Dabomstew y el equipo de UPR ZX. GNU GPL v3. Los archivos conservan sus cabeceras de licencia.

La integración inicial incluye el motor de Gen 3, el lector de ajustes y sus dependencias. Se retiraron el método de la mascota de escritorio, la dependencia del lanzador gráfico y el acceso a configuraciones externas por el directorio de trabajo. Se sustituyeron las comprobaciones de clases de otros juegos por comprobaciones de generación. Lockemon usa los ajustes y parches de Esmeralda en español (BPES revisión 0).

## Extensión a GB, GBC y Nintendo DS

Los manejadores de generaciones 1, 2, 4 y 5, sus tablas y parches, los códecs de texto y los archivos NDS proceden de la misma revisión GPL-3.0 indicada arriba. El ZIP de codeload de esa revisión tiene SHA-256 `7ec3214e6ca7b89dfb8d6a988021f11afc5326e32ce950503c42b9fc40a50ff1`. Se mantienen los créditos de BLZCoder, PPTxt y thenewpoketext. Se han retirado los métodos de imagen de mascota y la salida del proceso desde BLZ. Cada apertura NDS usa un directorio temporal privado con nombres por número de archivo y se libera al terminar. Las ROM se aportan en el dispositivo.

La plantilla de ajustes de Lockemon sigue siendo Emerald (S) para los presets compartidos. ZX adapta sus opciones a los datos del juego antes de randomizar. Las salas de Esmeralda española conservan el protocolo original. Las demás usan la receta v3 con huella de origen.

## Extensión a Nintendo 3DS

Los manejadores de VI y VII, Gen7Constants, el lector de texto, los offsets y los códecs de CTR proceden de la misma revisión de UPR ZX 4.6.1 bajo GPL-3.0. Se conservan las cabeceras originales. Se omite la mascota de escritorio y se usa un directorio temporal privado. Lockemon solo ofrece la salida LayeredFS de dos revisiones de CIA sin cifrar, comprobadas por SHA-256 completo y CRC de ZX. EncounterArchive lee los encuentros de VII por índice y copia las demás entradas por bloques. El usuario aporta la imagen y genera su mod en su dispositivo. La distribución de Lockemon no incluye esos mods.
