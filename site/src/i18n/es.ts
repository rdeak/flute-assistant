// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Strings } from './types';
// With its extension, so a script or a test run by node alone can import this file.
import { guideEs } from './guide/es.ts';

// Spanish, for Spain and Latin America alike (no word of one region only). The site speaks to the grown-ups (usted) and
// names no child's gender where a turn of phrase avoids it; what the app names takes the app's own word
// (values-es/strings.xml: Canciones, Afinador, Posiciones, Escúchame, Sostener), the notes in fixed do (Do³, La³).
// Where the app has no word, the Play listing's glossary gives it (docs/superpowers/specs/2026-12-17-four-more-languages-glossaries.md).
export const es: Strings = {
  meta: {
    title: 'Flute Assistant: afinador, metrónomo y notas de flauta para niños',
    description:
      'App de flauta gratis para Android que escucha mientras los niños tocan. Sin anuncios y sin conexión: afinador, metrónomo, juegos de notas y posiciones.',
  },
  skipLink: 'Ir al contenido',
  languageMenu: 'Idioma',
  getApp: 'Descargar',
  nav: { main: 'Principal', footer: 'Pie de página' },
  hero: {
    eyebrow: 'Para niños y niñas que aprenden flauta',
    title: 'La app de flauta que escucha a los niños mientras tocan',
    lead: 'Los niños tocan una canción con su propia flauta. Flute Assistant escucha al compás, pone una estrella bajo cada nota correcta y muestra qué cambiar en las demás.',
    chips: ['Gratis', 'Sin anuncios', 'Funciona sin conexión'],
    platform: 'Para teléfonos y tabletas Android',
  },
  badgeAlt: 'Disponible en Google Play',
  store: {
    alts: {
      listen:
        'Tú tocas y yo escucho. «Escúchame» casi al final de una canción: estrellas bajo las notas correctas, una flecha bajo una nota que llegó tarde y otra bajo una nota demasiado aguda, y la línea «Un poco más grave».',
      write:
        'Escribe una canción. Escúchala. La pantalla Canciones mientras se escribe: una canción corta en un pentagrama con los nombres de las notas, la nota más reciente resaltada en amarillo, las siete teclas de colores, de Do a Si, y un botón OK.',
      tuner:
        'Lleva la nota a casa. El afinador oye un La³ un poco bajo: la nota bajo su anillo, una flecha hacia arriba y la línea «Gira la flauta un poco hacia fuera».',
      hold: 'Sostén la nota. ¡Explota el globo! El juego Sostener: un globo marcado con Sol³ que crece hasta su tamaño completo, con la posición de Sol³ encima.',
      metronome:
        'Del caracol al guepardo. El metrónomo mientras suena: los tiempos de un compás como burbujas y el anillo de cinco animales, a la velocidad del conejo.',
      find: 'Busca la nota en el pentagrama. El juego Buscar: «¡Eso es!» sobre la nota pedida, encontrada en el pentagrama, con llamas por los aciertos seguidos y estrellas por la ronda hasta ahora.',
      fingers:
        'La posición de cada nota. La pantalla Posiciones: Sol en tres octavas, cada uno en un pequeño pentagrama junto a las llaves de la flauta, con las llaves que se pulsan rellenas.',
      tunes:
        'Más canciones para tocar. El panel que abre la carpeta en la pantalla Canciones: la línea que dice en qué canción entra, sobre dos botones, «Canciones en la web» y «Un archivo del teléfono».',
    },
    graphicAlt: 'Flute Assistant: el robot tocando la flauta, las palabras «¿Tocas la flauta? ¡Te escucho!» y las siete teclas de notas, de Do a Si.',
  },
  tabs: { flute: 'Canciones', metronome: 'Metrónomo', tuner: 'Afinador', notes: 'Notas', fingers: 'Posiciones' },
  listen: {
    title: 'Cómo funciona «Escúchame»',
    steps: [
      { title: 'La cuenta', text: 'El animal salta por una fila de piedras, una por cada clic, y luego arranca la canción.' },
      { title: 'Seguir el compás', text: 'La canción avanza a la velocidad elegida y no se detiene por los errores.' },
      {
        title: 'Ver qué cambiar',
        text: 'Una estrella significa que la nota estuvo bien. Una flecha dice si llegó pronto o tarde, o si fue demasiado aguda o grave, y una línea dice qué corregir.',
      },
    ],
    why: 'Mantener un pulso estable y seguir después de un fallo es lo que más cuesta al empezar, por eso manda el compás. Los signos señalan el camino sin puntos, y nada se guarda ni se graba.',
  },
  screens: {
    title: 'Cada pantalla, una ayuda para la flauta',
    lead: 'Cada pantalla practica algo que necesita quien empieza con la flauta. Los detalles están en la guía de práctica.',
    more: 'Cómo ayuda',
    library: 'Ver la biblioteca de canciones',
    cards: {
      write: {
        title: 'Escribir una canción y escucharla',
        text: 'Mantener pulsada una tecla da una nota larga; pulsarla un momento, una corta. La canción aparece en un pentagrama de verdad, y «Tocar» la reproduce con sonido de flauta.',
      },
      tuner: {
        title: 'Llevar la nota a casa',
        text: 'Nombra cualquier nota que se toque. Se elige una y se lleva la burbuja a su anillo: una línea dice qué cambiar, sin números que leer.',
      },
      hold: {
        title: 'Sostener la nota hasta que explote el globo',
        text: 'Se toca una nota y se mantiene. El globo crece mientras dura la nota y explota tras un compás entero.',
      },
      metronome: {
        title: 'Del caracol al guepardo',
        text: 'Cinco animales, del caracol al guepardo, marcan la velocidad. El clic sigue sonando con una partitura abierta en otra app.',
      },
      find: {
        title: 'Buscar la nota',
        text: 'Se desliza la nota a su línea o a su espacio del pentagrama. En Escuchar, se escribe de oído una canción corta.',
      },
      tunes: {
        title: 'Más canciones para tocar',
        text: 'Nuestra biblioteca de canciones tiene {count}, gratis, desde canciones infantiles hasta villancicos, por nivel y duración. Se abren en la app, igual que el archivo MusicXML de un docente.',
      },
      fingers: {
        title: 'La posición de cada nota',
        text: 'Cada nota desde el Do³ tres octavas hacia arriba, en una tabla con las llaves de la flauta transversal y las que se pulsan rellenas.',
      },
    },
  },
  who: {
    title: 'Para familias y docentes de flauta',
    parents: {
      title: 'Familias',
      points: [
        'Botones grandes y casi nada que leer, para que los niños se manejen solos.',
        'Una ronda de un juego o una vuelta de una canción dura unos minutos.',
        'Después de una vuelta, los signos muestran cómo fue. No se guarda ninguna puntuación.',
        'La guía de práctica de esta web explica qué practica cada pantalla y propone una rutina corta para casa.',
      ],
      guide: 'Leer la guía de práctica',
    },
    teachers: {
      title: 'Docentes de flauta',
      points: [
        'Elija la pieza de la semana en la biblioteca de canciones gratuita, por nivel y duración, o envíe la suya como archivo MusicXML.',
        'El metrónomo sigue sonando mientras el método está abierto en otra app.',
        'La tabla de posiciones está dibujada como un docente dibuja las posiciones a mano.',
      ],
      guide: 'Ver cómo ayuda cada pantalla a practicar',
      share: 'Compartir esta página',
      shareText: 'Flute Assistant: una app de flauta gratuita para niños que empiezan',
      copied: 'Enlace copiado',
    },
  },
  access: {
    title: 'Accesibilidad',
    items: [
      {
        icon: '🎨',
        title: 'Pensada para niños con daltonismo',
        text: 'Cada nota muestra su nombre: en las teclas, bajo el pentagrama, en los globos y en el afinador. El color nunca es la única pista.',
      },
      {
        icon: '🔊',
        title: 'En parte preparada para TalkBack',
        text: 'Cada botón tiene nombre, y las líneas de las pantallas Canciones, Afinador y Notas están configuradas para leerse cuando cambian. Leer el pentagrama y los dibujos de las posiciones sigue requiriendo la vista.',
      },
      {
        icon: '🌙',
        title: 'Día, noche y en horizontal',
        text: 'Un aspecto nocturno para practicar por la tarde, una vista en horizontal para el teléfono en el atril y una pantalla que no se apaga mientras se toca.',
      },
    ],
  },
  promises: {
    title: 'Lo importante para los adultos',
    items: [
      { icon: '🎁', text: 'Gratis' },
      { icon: '🚫', text: 'Sin anuncios' },
      { icon: '🙂', text: 'Sin cuenta' },
      { icon: '🔒', text: 'No graba ni envía nada' },
      { icon: '📴', text: 'Funciona sin conexión' },
      { icon: '🧒', text: 'PEGI 3' },
    ],
    privacyLink: 'Leer la política de privacidad',
  },
  faq: {
    title: 'Preguntas de las familias',
    items: [
      {
        q: '¿Flute Assistant es gratis?',
        a: 'Sí. Descargarla y usarla es gratis, sin anuncios, sin compras en la app y sin suscripción.',
      },
      {
        q: '¿Para qué edad es?',
        a: 'Para niños de primaria, de unos 6 a 12 años, que empiezan con la flauta. También la usan principiantes mayores.',
      },
      {
        q: '¿Cómo puedo ayudar a practicar en casa?',
        a: 'Una práctica corta puede seguir un orden: afinar el La³, unas notas largas con Sostener, escuchar la pieza con «Tocar», tocarla con «Escúchame» y después una ronda de Buscar. La [[guía de práctica|guide]] recorre cada paso y lo que practica.',
      },
      {
        q: '¿Hace falta una flauta de verdad?',
        a: 'Para algunas pantallas. Escribir una canción y escucharla, los juegos Buscar y Escuchar, el metrónomo y la tabla de posiciones funcionan sin ella. El afinador, «Escúchame» y los juegos Sostener y Escalas escuchan una flauta de verdad.',
      },
      {
        q: '¿Con qué flauta funciona?',
        a: 'Con la flauta transversal, desde el Do³ tres octavas hacia arriba: la flauta digital, el afinador y la tabla de posiciones cubren ese registro. El metrónomo sirve para cualquier instrumento.',
      },
      {
        q: '¿Muestra las posiciones de la flauta?',
        a: 'Sí. La pantalla Posiciones muestra cada nota desde el Do³ tres octavas hacia arriba, en una tabla con las llaves de la flauta transversal y las que se pulsan rellenas. El afinador muestra la posición de la nota que se está afinando.',
      },
      {
        q: '¿Sirve para niños con daltonismo?',
        a: 'Sí. Cada nota muestra su nombre, en las teclas, bajo el pentagrama de la flauta, en el afinador, en Buscar y en los globos de Sostener, así que quien ve los colores de otra manera nunca tiene que distinguir las notas por el color.',
      },
      {
        q: '¿La puede usar un niño o una niña que no ve?',
        a: 'En parte. Con TalkBack, el lector de pantalla de Android, cada botón tiene nombre, el metrónomo funciona de oído y las líneas de las pantallas Canciones, Afinador y Notas están configuradas para leerse cuando cambian. Leer el pentagrama y los dibujos de las posiciones requiere la vista, así que los juegos de notas y la tabla de posiciones son difíciles de usar sin ella.',
      },
      {
        q: '¿Cómo se afina una flauta con la app?',
        a: 'Abra el Afinador, elija La³ en «Afinar» y toque un La³ largo y estable. Si queda por encima de su anillo, el afinador dice que saque un poco la cabeza de la flauta; al pulsar ese consejo aparecen cuatro dibujos sobre cómo afinar la flauta. En otras notas dice qué cambiar, por ejemplo girar la flauta un poco hacia dentro. Cuando la nota llega a casa, dice «¡Perfecto!».',
      },
      {
        q: '¿Puedo añadir mis propias canciones?',
        a: 'Sí, como archivos MusicXML (.musicxml o .mxl). Lo más fácil es la [[biblioteca de canciones]] de esta web: en la app, pulse 📂 en la pestaña de la canción, luego «Canciones en la web», pulse una canción y abra la descarga con Flute Assistant. Para el archivo de un docente, pulse «Un archivo del teléfono». La app acepta canciones de una sola línea, con su armadura, su anacrusa y sus repeticiones, y avisa cuando un archivo tiene algo que aún no sabe escribir. La canción nueva entra en la canción que está abierta y sustituye lo que tenía, así que abra antes una vacía.',
      },
      {
        q: '¿Necesita internet?',
        a: 'No. La app funciona sin conexión y nunca se conecta a internet por sí misma. Solo la biblioteca de canciones, una página de esta web, necesita conexión.',
      },
      {
        q: '¿Por qué pide el micrófono?',
        a: 'El afinador, «Escúchame» y los juegos Sostener y Escalas necesitan oír la flauta. El sonido se analiza en la memoria del teléfono mientras se toca, y nunca se graba, se guarda ni se envía a ninguna parte.',
      },
      {
        q: '¿Hay un rincón para adultos?',
        a: 'Sí: mantenga pulsado el robot de la parte superior de la app. Se abren los créditos, con la versión de la app y un enlace a esta web. Las canciones nuevas entran en la pantalla Canciones, con 📂 en la pestaña de la canción.',
      },
      {
        q: '¿Hay versión para iPhone o iPad?',
        a: 'Todavía no. Flute Assistant es para teléfonos y tabletas Android (Android 7.0 o posterior), en Google Play.',
      },
      {
        q: '¿En qué idiomas está?',
        a: 'En inglés, croata, español, italiano, alemán y francés. Sigue el idioma del teléfono, y la bandera de la parte superior de la pantalla lo cambia.',
      },
    ],
  },
  cta: {
    title: '¿Listos para tocar?',
    text: 'Descargue Flute Assistant gratis: la primera canción puede sonar hoy mismo, a velocidad de caracol si hace falta.',
    qr: '¿No está en el teléfono? Escanee este código con su teléfono Android para abrir Google Play.',
    qrAlt: 'Código QR que abre Flute Assistant en Google Play',
  },
  footer: {
    madeBy: 'Hecho en Croacia por Bertlab d.o.o.',
    contact: 'Contacto',
    privacy: 'Política de privacidad',
    home: 'Inicio',
    playTrademark: 'Google Play y el logotipo de Google Play son marcas de Google LLC.',
    robot:
      'El robot de Android se ha reproducido o modificado a partir de un trabajo creado y compartido por Google, y se usa según los términos de la licencia Creative Commons 3.0 Reconocimiento.',
  },
  privacy: {
    title: 'Política de privacidad de Flute Assistant',
    description: 'Cómo tratan los datos Flute Assistant y esta web: la app no recopila nada y nada sale de su dispositivo.',
    back: 'Volver a Flute Assistant',
  },
  tunes: {
    title: 'Biblioteca de canciones',
    metaTitle: 'Partituras de flauta gratis para principiantes',
    description:
      'Canciones fáciles de flauta para principiantes, {count} en total: canciones infantiles, el Himno de la alegría y otros temas famosos, villancicos e himnos, por nivel y duración.',
    lead: 'Partituras de flauta gratis para principiantes: canciones infantiles, canciones populares, temas clásicos famosos y villancicos, como archivos MusicXML. Pulse una y ábrala con la app: entra en la canción que está abierta.',
    how: 'Si el teléfono no ofrece Flute Assistant para una canción, pulse 📂 en la pestaña de la canción en la app, luego «Un archivo del teléfono», y elija la canción en Descargas. «Canciones en la web», en el mismo panel, le devuelve aquí.',
    levelLabel: 'Nivel',
    lengthLabel: 'Duración',
    all: 'Todas',
    lengths: ['Corta', 'Media', 'Larga'],
    levelSpoken: 'Nivel {n} de 3',
    lengthSpoken: ['corta', 'de duración media', 'larga'],
    noun: { one: 'canción', other: 'canciones' },
    nounOf: { one: 'canción', other: 'canciones' },
    countAll: '{total} {noun}',
    countSome: '{n} de {total} {noun}',
    jump: 'Ir a una letra',
    empty: 'Ninguna canción coincide con esta selección. Pruebe «Todas».',
    scales: {
      jump: 'Escalas y arpegios ↓',
      title: 'Escalas y arpegios',
      lead: 'Abra una en la app y pulse «Escúchame». Cada una está a la velocidad que sugieren los exámenes por grados para su grado.',
      grade: 'Grado {n}',
      scale: 'Escala',
      arpeggio: 'Arpegio',
      tongued: 'picado',
      slurred: 'ligado',
      octave: 'una octava',
      twelfth: 'una duodécima',
      twoOctaves: 'dos octavas',
      major: 'mayor',
      minor: 'menor',
      natural: 'natural',
      harmonic: 'armónica',
      melodic: 'melódica',
      chromatic: 'Escala cromática desde {note}',
      dominantSeventh: 'Séptima de dominante en {Note} mayor',
      diminishedSeventh: 'Séptima disminuida desde {note}',
    },
  },
  guide: guideEs,
  suggest: { text: 'Esta página también está en español.', open: 'Leerla en español', dismiss: 'No, gracias' },
  notFound: {
    title: 'Página no encontrada',
    text: 'Esta página salió volando como una nota soplada demasiado fuerte. Volvamos al inicio.',
    home: 'Ir a la página de inicio',
  },
  app: {
    description:
      'Una app gratuita para Android para niños de primaria que aprenden flauta, con flauta digital, metrónomo, afinador de flauta, juegos de lectura de notas y tabla de posiciones de flauta.',
    features: [
      'Flauta digital con siete teclas de notas y cuatro botones de octava, desde el Do³ tres octavas hacia arriba, con sostenidos, bemoles y ligaduras, que escribe la canción en un pentagrama y la reproduce con el sonido de una flauta de verdad',
      'Escúchame: escucha al compás una canción tocada con una flauta de verdad, da una estrella por cada nota correcta y dice qué cambiar',
      'Metrónomo con cinco velocidades de animales y de dos a seis tiempos por compás',
      'Afinador de flauta con consejos, posiciones y una guía para afinar, sin números',
      'Cuatro juegos de notas: Buscar (colocar la nota nombrada en el pentagrama con clave de sol), Escuchar (escribir de oído una canción corta), Sostener (mantener una nota larga en la flauta hasta que explote un globo) y Escalas (tocar de memoria una escala o un arpegio)',
      'Biblioteca de canciones: canciones gratuitas en la web que se abren en la app; también se abren los archivos MusicXML del teléfono',
      'Tabla de posiciones de flauta: cada nota desde el Do³ tres octavas hacia arriba, con todas las llaves de la flauta transversal',
      'El color nunca es la única pista: cada nota muestra su nombre, para niños con daltonismo; en parte preparada para TalkBack (cada botón con nombre, las líneas de las pantallas Canciones, Afinador y Notas configuradas para leerse)',
      'La pantalla no se apaga mientras se toca',
      'Sin anuncios, sin cuenta, sin recopilar datos, funciona sin conexión',
    ],
    accessibility:
      'Cada nota muestra su nombre, así que el color nunca es la única pista para los niños con daltonismo. Con TalkBack cada botón tiene nombre y las líneas de las pantallas Canciones, Afinador y Notas están configuradas para leerse; leer el pentagrama y los dibujos de las posiciones requiere la vista.',
  },
};
