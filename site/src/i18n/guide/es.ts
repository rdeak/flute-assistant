// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Guide } from '../types';

// The practice guide in Spanish, written to a parent or a flute teacher (usted), from the English one: each card tells
// one view of the app as its picture shows it, every reason comes from the app's own design record, nobody is named and
// nothing is promised. No child is gendered: what the child does is said with "se" ("se toca"), the child is "quien
// escribe" or "quien aprende", the pupils "su alumnado"; a teacher is "docente", whose article is masculine. What the
// app names, and what a line in it says, is the app's own Spanish (values-es/strings.xml).
export const guideEs: Guide = {
  meta: {
    title: 'Cómo ayuda Flute Assistant a practicar la flauta',
    description:
      'Para familias y docentes de flauta: qué hace cada pantalla de Flute Assistant, por qué funciona así, cómo usarla en casa y qué practica.',
  },
  nav: 'Guía de práctica',
  title: 'Cómo ayuda Flute Assistant a practicar',
  lead: 'Un recorrido por cada pantalla: para qué sirve, por qué funciona así y cómo sacarle el máximo partido en casa. Escrito para familias y docentes de flauta. ¿No sabe qué hacer en la app? Pulse el robot de arriba y le enseñará la pantalla que está abierta.',
  routine: {
    title: 'Una práctica corta, de principio a fin',
    lead: 'Esta es una forma de usarla, desde el calentamiento hasta un último juego. La pantalla no se apaga mientras se toca. Pulse un paso para leer más.',
    steps: {
      tune: 'Calentar la flauta y afinarla con el La³.',
      hold: 'Unas notas largas, un globo para cada una.',
      play: 'Escuchar la pieza de hoy siguiendo las notas.',
      listen: 'Tocar la pieza con el compás y corregir lo que dicen los signos.',
      find: 'Terminar con una ronda de lectura de notas.',
      chart: 'Consultar la posición siempre que haya dudas con una nota.',
    },
  },
  parts: {
    does: 'Qué se hace',
    why: 'Por qué funciona así',
    how: 'Cómo usarlo',
    practises: 'Qué practica',
  },
  skills: {
    beat: 'Un pulso estable',
    lengths: 'La duración de las notas',
    reading: 'La lectura de notas',
    ear: 'El oído',
    intune: 'Tocar afinado',
    tone: 'Sonido y respiración',
    fingerings: 'Las posiciones',
    slurs: 'Ligado y picado',
    piece: 'Tocar una pieza entera',
    memory: 'Tocar de memoria',
  },
  chapters: {
    flute: {
      title: 'La pieza: en el papel, en el oído, en la flauta',
      lead: 'En la pantalla Canciones vive una pieza. Primero se escribe, luego se escucha y después se toca con la flauta de verdad mientras el teléfono escucha. Al instalar la app ya espera Twinkle, Twinkle con un piano que acompaña, y un toque en el robot da ayuda sobre la vista que esté abierta.',
    },
    metronome: {
      title: 'Un pulso con nombre de animal',
      lead: 'La pantalla Metrónomo marca el tiempo de todo lo que se toca fuera de la app: escalas, el método, una pieza en papel.',
    },
    tuner: {
      title: 'Hacia dónde, y qué hacer',
      lead: 'La pantalla Afinador responde dos preguntas que al empezar no se pueden responder por cuenta propia: ¿qué nota estoy tocando y está afinada?',
    },
    notes: {
      title: 'Leer, escuchar, notas largas y escalas, como juegos',
      lead: 'La pantalla Notas tiene cuatro juegos cortos. Dos se juegan con un dedo sobre el pentagrama y dos con la flauta.',
    },
    fingers: {
      title: 'Cada posición, dibujada como la dibuja un docente',
      lead: 'La pantalla Posiciones es la tabla de posiciones que un docente escribe a mano, para cada nota que toca la flauta.',
    },
  },
  cards: {
    write: {
      title: 'Escribir una canción',
      does: 'Al pulsar las teclas de notas, la canción aparece en un pentagrama de verdad, con los nombres de las notas. Cuanto más se mantiene una tecla, más larga es la nota, de una semicorchea a un compás entero, y vuelve a empezar. Una línea azul marca dónde va la siguiente: un toque en una nota escribe detrás, un segundo toque la cambia.',
      why: 'El pentagrama se escribe como en un libro impreso, así que coincide con el método. La duración sale solo de mantener la tecla, sin botones de figuras. Cada tecla muestra exactamente la nota que escribe, con su octava: la app nunca decide la octava en lugar de quien escribe.',
      how: 'Se pueden copiar unos compases de la pieza de la semana en una canción guardada, diciendo el nombre de cada nota, y luego escribir una propia. Inventar una es una forma rápida de oír qué hace una nota larga, un silencio o una ligadura.',
      shotAlt:
        'La pantalla Canciones: una canción de siete notas en un pentagrama con sus nombres debajo, la última creciendo mientras se mantiene su tecla, cuatro botones de octava, siete teclas de notas y las teclas de alteraciones, ligaduras, silencios y respiraciones.',
    },
    play: {
      title: 'Tocar: oír cómo suena',
      does: '«Tocar» cuenta un compás y luego toca la canción con el sonido de una flauta de verdad, grabada. Un animal salta de nota en nota y el pentagrama se desliza por debajo, así que la nota que suena se queda casi siempre en el mismo sitio de la pantalla.',
      why: 'La cuenta es la misma que usa «Escúchame». La música se desliza mientras el animal se queda quieto, así es fácil seguir la nota que suena.',
      how: 'Escuchar una vez señalando cada nota cuando suena. Escuchar otra vez con la flauta en la mano, poniendo las posiciones sin soplar. Si la canción pasa demasiado rápido para seguirla, bajar antes la velocidad.',
      shotAlt:
        '«Tocar» a mitad de una canción: un conejo sobre la nota que suena, un rectángulo amarillo detrás de esa nota y de su nombre en la fila de nombres, y un botón Parar.',
    },
    listen: {
      title: 'Escúchame: tocarla con la flauta de verdad',
      does: 'Se toca la canción con la propia flauta mientras el teléfono escucha. Unas piedras cuentan un compás, luego la canción arranca y no espera. Cada nota recibe un signo: una estrella si está bien, una flecha si llega pronto o tarde, aguda o grave, un reloj de arena o una mano si se suelta pronto o se alarga.',
      why: 'Un pulso estable, y seguir tras un error, es lo que más falta al empezar, así que manda el compás. Los signos no dan puntos ni se guardan. Si la app no sabe bien cuándo se oyó el clic, no dice pronto ni tarde. Los silencios nunca se juzgan y nada se graba.',
      how: 'Empezar más despacio de lo que parece necesario, con el caracol o la tortuga, y hacer lo que dicen las palabras sobre la música. Si casi todo son estrellas, subir un poco la velocidad; tras «Prueba más despacio», bajarla. Poner el teléfono cerca de la flauta. Con el pulso firme, probar la campana que quita el clic.',
      shotAlt:
        '«Escúchame» casi al final de una canción: dos estrellas, una flecha a la derecha bajo una nota que llegó tarde, una flecha hacia abajo bajo otra demasiado aguda y la línea «Un poco más grave».',
    },
    speed: {
      title: 'La velocidad y el compás',
      does: 'Un toque en el tambor sobre el pentagrama abre ahí mismo el anillo del metrónomo: cinco animales del caracol al guepardo para la velocidad, − y + para dos a seis tiempos por compás y una campana que enciende o apaga el clic en «Escúchame» y en la cuenta de «Tocar».',
      why: 'La app tiene una sola velocidad: si cambia aquí o en la pantalla Metrónomo, cambian las dos, y cada canción guardada recuerda la suya. La campana existe porque bajar el volumen del teléfono también silenciaría «Tocar».',
      how: 'Elegir el animal más lento con el que se toca la canción entera sin parar. El guepardo puede esperar. Poner los tiempos de la pieza y ver cómo se mueven con ellos las barras de compás del pentagrama.',
      shotAlt:
        'El panel de velocidad de la flauta: cuatro burbujas de tiempo entre − y +, el anillo del tempo con sus cinco animales y el conejo en el mando, una campana y un botón OK.',
    },
    books: {
      title: 'Canciones guardadas y la biblioteca de canciones',
      does: 'Seis canciones guardadas, cada una con su número del 1 al 6 y sus primeras notas debajo. 📂 en la pestaña de la canción carga una nueva, de la biblioteca de canciones de esta web o de un archivo del teléfono, en lugar de la canción que está abierta.',
      why: 'Una canción se encuentra por su número, nunca por el nombre de un archivo, y el panel muestra en qué canción entrará la nueva antes de elegir nada.',
      how: 'Guardar ahí las piezas de la clase. Un docente puede guardar una pieza como MusicXML desde un programa de partituras y enviarla a casa. La app acepta canciones de una sola línea y avisa cuando un archivo tiene algo que aún no sabe escribir. Una canción nueva sustituye a la abierta; 🗑️ bajo la clave la vacía antes.',
      shotAlt:
        'El panel «Canciones guardadas» bajo la pestaña de la canción: seis canciones, cada una con su número; la primera, abierta y azul, muestra sus primeras notas, las demás están vacías.',
    },
    ring: {
      title: 'El anillo de animales',
      does: 'Se arrastra el mando amarillo por el anillo o se pulsa un animal: caracol, tortuga, pato, conejo o guepardo. − y + ponen de dos a seis tiempos por compás, y el primer tiempo suena más agudo. El animal salta en cada tiempo que se oye. El metrónomo sigue sonando con otra app abierta y se para desde su notificación.',
      why: 'Los términos italianos de tempo y los pulsos por minuto son jerga que en primaria no se conoce, así que las velocidades son cinco animales, con el número de la velocidad en el centro del anillo. No hay subdivisiones ni nada que ajustar aparte de la velocidad y los tiempos.',
      how: 'Usarlo para todo lo que no está en la app: escalas, notas largas, el método. Dar palmas o decir el ritmo con el clic antes de tocarlo, y quedarse en un animal lento hasta que la pieza suene regular.',
      shotAlt:
        'La pantalla Metrónomo mientras suena: los tiempos de un compás como burbujas, con el animal en la que suena, y el anillo del tempo con un caracol, una tortuga, un pato, un conejo y un guepardo.',
    },
    which: {
      title: '¿Cuál? Nombrar la nota que se toca',
      does: 'Se toca cualquier nota. El afinador la nombra y hace flotar una burbuja sobre o bajo el anillo de la nota, con su posición debajo. Si la nota no está afinada, una línea dice hacia dónde girar un poco la flauta, hacia dentro o hacia fuera. Cuando la burbuja entra en su anillo, la línea dice «¡Perfecto!».',
      why: 'Una aguja y un número dicen que algo va mal, pero no qué hacer. Por eso el afinador no muestra números: dice hacia dónde se desvía la nota y qué cambiar. También es algo más generoso que un afinador profesional con lo que cuenta como afinado, porque el sonido de quien empieza tiembla.',
      how: 'Úselo cuando una nota suene rara: ¿es siquiera la nota que se quería tocar? Si el afinador nombra otra, busque la posición en la pantalla Posiciones. Pida una nota larga y estable, cerca del teléfono.',
      shotAlt:
        'La vista «¿Cuál?» del afinador oyendo un La³ un poco bajo: la burbuja bajo su anillo, una flecha hacia arriba, la línea «Gira la flauta un poco hacia fuera» y la posición del La³.',
    },
    tune: {
      title: 'Afinar: una nota, sostenida hasta llegar a casa',
      does: 'Se elige una nota con las flechas, se pulsa el anillo para oírla, luego se toca y se lleva la burbuja a casa. Están todas las notas desde el Do³ grave, tres octavas hacia arriba, con su posición. En el La³ la línea habla de la cabeza de la flauta, en otras notas de girarla; una nota equivocada recibe «Revisa tus dedos».',
      why: 'Una nota elegida deja quieto el objetivo. Una nota equivocada no lo mueve: aparece en su propio color arriba o abajo de la ventana, así se distingue de una desafinada. La octava de arriba o de abajo pide un aire más suave o más rápido, porque el soplo excesivo se corrige con el aire.',
      how: 'Empezar aquí cada práctica, con un La³ largo. Luego elegir las dos o tres notas de la pieza que suenan desafinadas y sostener cada una hasta que llegue a casa: notas largas con un objetivo a la vista.',
      shotAlt:
        'La vista «Afinar» del afinador: La³ en su anillo entre las dos flechas que eligen la nota, la línea «Toca La3» y la posición del La³ debajo.',
    },
    howtotune: {
      title: 'Cómo afinar la flauta',
      does: 'Cuatro tarjetas con dibujos: calentar antes la flauta; afinar con el La³ metiendo o sacando la cabeza el grosor de una moneda; comprobar cada nota; y qué hacer si una nota sigue desafinada. Un toque en la línea del afinador las abre siempre que habla de la cabeza de la flauta o de girarla.',
      why: 'Saber que una nota está baja no dice qué cambiar en la flauta, así que las tarjetas lo muestran. Cada una es un dibujo con una o dos frases, porque quien sostiene la flauta es quien tiene que leerla.',
      how: 'Recorrer las cuatro tarjetas una vez, con la flauta en la mano. Después, las dos primeras son la rutina antes de cada práctica: unas notas largas para calentar la flauta y luego el La³.',
      shotAlt:
        'La segunda tarjeta de «Cómo afinar la flauta»: dos dibujos de una flauta, uno con la cabeza metida y otro con la cabeza sacada, sobre las palabras «Afina con La3».',
    },
    find: {
      title: 'Buscar: del nombre al lugar',
      does: 'Aparece el nombre de una nota, se desliza un dedo arriba y abajo por el pentagrama hasta su línea o su espacio y luego se suelta. Diez notas forman una ronda. Los aciertos seguidos encienden llamas, y la ronda termina con un trofeo.',
      why: 'No hay números en la pantalla: una ronda termina con un trofeo y las teclas de las notas pedidas, sin puntuación. Un toque cancelado no cuenta como respuesta, y una nota encontrada a la primera bastantes veces gana una estrella en su tecla.',
      how: 'Una ronda al día basta. Con «Elegir», la ronda se limita a las notas de la pieza actual; añada una nota nueva cuando lo haga el docente.',
      shotAlt:
        'El juego Buscar: la nota pedida, encontrada en el pentagrama, con «¡Eso es!», cuatro llamas por cuatro aciertos seguidos y cuatro estrellas por la ronda hasta ahora.',
    },
    hear: {
      title: 'Escuchar: del sonido al papel',
      does: 'El teléfono toca una frase corta y muestra su primera nota en el pentagrama. El resto se escribe de oído, nota a nota, deslizando y soltando igual que en Buscar. El botón del altavoz vuelve a tocar la frase tantas veces como haga falta.',
      why: 'El pentagrama y el gesto son los de Buscar; las notas llegan por el oído. Las frases empiezan con dos notas, crecen hasta cuatro cuando salen bien y se acortan tras un fallo. Se mueven por grados y terceras, porque al empezar se oyen los grados mucho antes que los saltos.',
      how: 'Pedir que se cante la frase antes de escribirla. Volver a escucharla siempre está permitido. Al principio, pocas notas en «Elegir».',
      shotAlt:
        'El juego Escuchar: la primera nota de una frase en el pentagrama, un hueco con un signo de interrogación para la siguiente y el botón del altavoz que vuelve a tocar la frase.',
    },
    hold: {
      title: 'Sostener: notas largas con un globo',
      does: 'Se toca la nota del globo y se sostiene. El globo crece mientras suena esa nota y explota cuando está lleno, tras un compás de cuatro tiempos lentos. Si la nota se corta, baja para otro intento. Otra nota no hace crecer nada, y la línea dice qué cambiar. La posición está encima.',
      why: 'El volumen, la afinación y sostener más allá de lleno nunca se juzgan, y cada globo pide el mismo compás entero. Cuando el sonido se fuerza, el globo tiembla y la línea dice «Aire más suave».',
      how: 'Hacer una ronda al empezar la práctica, justo después de afinar. Respirar cuando la línea dice «Respira» y luego tocar suave y parejo. Con «Elegir» se escogen las notas; añada las nuevas.',
      shotAlt: 'El juego Sostener: un globo marcado con Sol³ casi en su tamaño completo, la línea «Suave y estable» y la posición del Sol³ encima.',
    },
    scales: {
      title: 'Escalas: de memoria, nota a nota',
      does: 'Se toca una escala o un arpegio con la flauta, y solo se da la primera nota. Cada nota correcta aparece en el pentagrama, y el juego espera la siguiente. Si la nota no es esa, la línea dice «Inténtalo otra vez». Tras el segundo fallo el juego muestra la nota y su posición, y la escala sigue desde ahí.',
      why: 'Se practica una sola cosa, la memoria: qué notas vienen y en qué orden, subiendo y bajando. Por eso no hay clic, y el ritmo, el volumen y el sonido no se juzgan. Para una escala al compás, con todas las notas a la vista, abra una de la biblioteca de canciones y pulse «Escúchame».',
      how: 'Empezar por la escala que puso el docente, en una octava. El juego se abre con cuatro dibujos: escalas, arpegios, cromáticas y séptimas. Se pulsa uno y luego la pegatina que se quiere tocar. Un toque en el nombre de la escala la alarga. Una ronda sin ninguna nota mostrada llena una parte de la pegatina de esa escala.',
      shotAlt:
        'El juego Escalas: Sol mayor en una octava, las primeras notas en el pentagrama, un hueco con un signo de interrogación para la siguiente y la línea «Toca la siguiente».',
    },
    pick: {
      title: 'Elegir: escoger las notas',
      does: '«Elegir» abre las quince notas que pueden pedir los juegos, desde el Do³ dos octavas hacia arriba. Un toque enciende o apaga una nota, y un interruptor decide si una nota suena al encontrarla.',
      why: 'Qué notas se practican se decide en casa y con el docente, así que la app nunca añade una nota por su cuenta.',
      how: 'Encender solo las notas vistas en clase. La misma elección vale para los tres juegos Buscar, Escuchar y Sostener, así que Escuchar y Sostener también practican esas notas.',
      shotAlt: 'El selector de notas: quince teclas de notas con Do³ a Sol³ encendidas, un interruptor para el sonido y un botón OK.',
    },
    chart: {
      title: 'La tabla de posiciones',
      does: 'Se pulsa una nota, con ♯♭ para un sostenido o un bemol, y se ve esa nota en cada octava que toca la flauta: en un pentagrama, por su nombre y como las llaves de la flauta, con las que se pulsan rellenas. Mano izquierda y derecha están marcadas. Un toque en una tabla abre esa nota en el afinador.',
      why: 'Está dibujada como los docentes de flauta escriben a mano las posiciones para su alumnado: cada llave de una flauta transversal donde la tiene la hoja escrita a mano, incluidas las llaves de trino.',
      how: 'Ábrala cuando haya dudas con una nota de la pieza; después pulse la tabla y compruebe la nota en el afinador.',
      shotAlt:
        'La pantalla Posiciones: Sol en tres octavas, cada uno en un pequeño pentagrama junto a las llaves de la flauta, con las que se pulsan rellenas, y las teclas de notas debajo.',
    },
  },
  corner: {
    nav: 'Para adultos',
    title: 'Un rincón para adultos',
    lead: 'Un lugar de la app es para usted y no para quien aprende. Se esconde detrás del robot de la parte superior de la pantalla.',
    card: 'Los créditos: mantener pulsado el robot',
    parts: {
      has: 'Qué contiene',
      why: 'Por qué está escondido',
      how: 'Cómo usarlo',
    },
    has: 'Mantenga pulsado el robot de la parte superior de la app y se abren los créditos, con la versión de la app, la dirección de esta web como enlace y los nombres que hay detrás de la app y de sus sonidos.',
    why: 'Una pulsación larga es la puerta de los adultos. Un toque corto en el robot es para quien aprende: empieza la visita de la pantalla abierta. Los créditos son para usted, y nada en ellos es un control para quien aprende.',
    how: 'Consulte aquí la versión cuando informe de un problema, y pulse la dirección para abrir esta web. Las piezas nuevas entran con 📂 en la pantalla Canciones.',
    shotAlt:
      'Los créditos sobre la pantalla Canciones: el nombre y la versión de la app, la dirección de la web, el copyright, las líneas sobre el robot y los sonidos de la flauta y del piano, y un botón OK.',
    feedback: {
      title: 'Cuéntenos qué tal va',
      text: '¿Dónde se atascó quien aprende y qué le gustó? Si es madre, padre o enseña flauta, con una o dos frases basta.',
      link: 'Escríbanos',
    },
  },
  toChapters: 'Todos los capítulos',
  cta: {
    title: 'Pruébela en la próxima práctica',
    text: 'Flute Assistant es gratis, sin anuncios y sin cuenta que crear.',
  },
};
