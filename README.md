# Tele al Día

App para Android TV que busca actualizaciones de las apps instaladas, comprueba que sirvan para la tele, las descarga y abre el instalador.

- **Google Play**: abre la tienda para las apps instaladas desde allí.
- **F-Droid y GitHub**: descarga, comprueba procesador, versión de Android, firma y número de versión, e instala.
- **Búsqueda diaria**: busca sola cada día y lo enseña al abrirla. No instala nada sin confirmar.
- **Mi pantalla**: pantalla de inicio ligera, opcional: hora, tiempo de tres días (Open-Meteo), estado de internet, favoritas, HDMI y antena, y PIN para las apps que elijas.
- **Español y árabe**: se elige en Diseño. Los textos del código están en español y su traducción en `app/src/main/assets/ar.tsv`.
- **Diseño**: colores, fondos, tamaño de letra, fecha hijri, colores de Ramadán y los Eid, y colores más oscuros de 21:00 a 7:00.
- **Álbum**: hasta 30 fotos y vídeos enviados desde el móvil, con su nombre y con música.
- **Para la casa**: cumpleaños, wifi para invitados con código QR, temporizador de cocina y de dormir.
- **Citas y nota**: citas de la familia con fecha, con aviso la víspera, esa mañana y una hora antes, y una nota fija en Mi pantalla.
- **Limpiar**: lo que ocupa, la memoria y la última vez que se abrió cada app; borra archivos temporales, cierra apps, borra sus datos, las desinstala. Las que vinieron con la tele también se pueden desactivar o borrar (`pm uninstall --user 0`: el sistema guarda su copia de fábrica) y recuperar después (`cmd package install-existing`). Usa la depuración USB de Android contra la propia tele (127.0.0.1): hay que aceptarlo una vez en la pantalla, y después la app la enciende solo mientras se limpia y la apaga al salir. Las órdenes son fijas y no se alcanzan desde la página del móvil.
- **Cámara**: botón que abre [Mi Cámara](https://github.com/berguemzina-eng/MiCamara-App). Los avisos de movimiento los da esa app.
- **Apps solas**: abre una app a su hora o al encender la tele, con una cuenta atrás que se puede parar.
- **Tiempo de los niños**: minutos al día en el modo niños; al acabarse, la tele pide el PIN.
- **Horas de silencio**: de noche los avisos salen sin sonido.
- **Copia semanal**: guarda los ajustes en la propia tele y permite volver a ellos.
- **Registro de fallos**: si la app se cierra por un error, queda apuntado en Acerca de. No se envía.
- **Teclado**: opcional; escribe con el mando o con lo que llega del móvil. No guarda nada.
- **Modo niños**: solo las apps elegidas; para salir hace falta el PIN.
- **Desde el móvil**: abrir apps y enlaces, enviar mensajes, APK y una foto que sale al momento sin guardarse, poner recordatorios y guardar o recuperar una copia de los ajustes, con un código QR y por la red de casa.
- **Salvapantallas**: reloj con tus fondos o tus fotos.
- **Android de la tele**: abre el buscador oficial de Xiaomi. Ninguna app puede instalar el sistema.

El APK se compila solo con cada cambio y queda en **Releases → latest → TeleAlDia.apk**.

`firma/telealdia.p12` es la clave con la que se firma. Si se pierde o se cambia, habrá que desinstalar la app para instalar versiones nuevas.

Letra: IBM Plex Sans Arabic, con licencia SIL OFL 1.1 (`licencias/IBMPlexSansArabic-OFL.txt`).
