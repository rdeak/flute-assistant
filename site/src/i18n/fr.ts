// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Strings } from './types';
// With its extension, so a script or a test run by node alone can import this file.
import { guideFr } from './guide/fr.ts';

// French, for France and Canada alike. The site speaks to the grown-ups (vous) and gives the child no gender ("votre
// enfant", with no agreeing word); what the app names takes the app's own word (values-fr/strings.xml: Chansons,
// Accordeur, Doigtés, Écoute-moi, Tenir), the notes in fixed do (Do³, La³). A no-break space (U+00A0) stands before
// colons, semicolons, ! and ?, and inside the guillemets, as in the Play listing. Where the app has no word, the Play
// listing's glossary gives it (docs/superpowers/specs/2026-12-17-four-more-languages-glossaries.md).
export const fr: Strings = {
  meta: {
    title: 'Flute Assistant : accordeur, métronome et notes de flûte pour enfants',
    description:
      'Appli de flûte gratuite pour Android qui écoute les enfants jouer. Sans pub, hors ligne : accordeur, métronome animal, jeux de notes et doigtés.',
  },
  skipLink: 'Aller au contenu',
  languageMenu: 'Langue',
  getApp: 'Télécharger',
  nav: { main: 'Menu principal', footer: 'Pied de page' },
  hero: {
    eyebrow: 'Pour les enfants qui apprennent la flûte',
    title: 'L’appli de flûte qui écoute votre enfant jouer',
    lead: 'Votre enfant joue une chanson sur sa propre flûte. Flute Assistant écoute en mesure, met une étoile sous chaque note juste et montre ce qu’il faut changer pour les autres.',
    chips: ['Gratuite', 'Sans pub', 'Hors ligne'],
    platform: 'Pour téléphones et tablettes Android',
  },
  badgeAlt: 'Disponible sur Google Play',
  store: {
    alts: {
      listen:
        'Tu joues, j’écoute ! « Écoute-moi » vers la fin d’une chanson : des étoiles sous les notes justes, une flèche sous une note arrivée en retard et une sous une note trop aiguë, et la ligne « Un peu plus grave ».',
      write:
        'Écris une chanson. Réécoute-la. L’écran Chansons pendant l’écriture : une courte chanson sur une portée avec le nom des notes, la dernière note surlignée en jaune, les sept touches colorées de Do à Si et un bouton OK.',
      tuner:
        'Ramène la note à la maison. L’accordeur entend un La³ un peu bas : la note sous son anneau, une flèche vers le haut et la ligne « Tourne la flûte un peu vers l’extérieur ».',
      hold: 'Tiens la note, le ballon éclate ! Le jeu Tenir : un ballon marqué Sol³ qui grandit jusqu’à sa pleine taille, avec le doigté de Sol³ au-dessus.',
      metronome:
        'De l’escargot au guépard. Le métronome en marche : les temps d’une mesure en bulles et l’anneau de cinq animaux, réglé sur la vitesse du lapin.',
      find: 'Trouve la note sur la portée. Le jeu Trouver : « C’est ça ! » au-dessus de la note demandée, trouvée sur la portée, avec des flammes pour les réussites d’affilée et des étoiles pour la manche en cours.',
      fingers:
        'Le doigté de chaque note. L’écran Doigtés : Sol sur trois octaves, chacun sur une petite portée à côté des clés de la flûte, les clés à appuyer noircies.',
      tunes:
        'Encore des chansons à jouer. Le panneau que le dossier ouvre sur l’écran Chansons : la ligne qui dit dans quelle chanson le morceau va, au-dessus de deux boutons, « Chansons sur le site » et « Un fichier du téléphone ».',
    },
    graphicAlt: 'Flute Assistant : le robot qui joue de la flûte, les mots « Tu joues de la flûte ? Je t’écoute ! » et les sept touches de notes, de Do à Si.',
  },
  tabs: { flute: 'Chansons', metronome: 'Métronome', tuner: 'Accordeur', notes: 'Notes', fingers: 'Doigtés' },
  listen: {
    title: 'Comment marche « Écoute-moi »',
    steps: [
      { title: 'Le décompte', text: 'L’animal saute sur une rangée de pierres, une par clic, puis la chanson démarre.' },
      { title: 'Suivre la pulsation', text: 'La chanson avance à la vitesse choisie et ne s’arrête pas pour les erreurs.' },
      {
        title: 'Voir quoi changer',
        text: 'Une étoile veut dire que la note était juste. Une flèche dit si elle est arrivée trop tôt ou trop tard, ou si elle était trop aiguë ou trop grave, et une ligne dit quoi corriger.',
      },
    ],
    why: 'Garder une pulsation régulière et continuer après une erreur, c’est ce qui est le plus dur au début : c’est donc la pulsation qui mène. Les signes montrent le chemin sans points, et rien n’est conservé ni enregistré.',
  },
  screens: {
    title: 'Chaque écran, un ami de la flûte',
    lead: 'Chaque écran fait travailler quelque chose dont un jeune flûtiste a besoin. Les détails sont dans le guide d’entraînement.',
    more: 'Comment ça aide',
    library: 'Parcourir la bibliothèque de chansons',
    cards: {
      write: {
        title: 'Écrire une chanson et la réécouter',
        text: 'Un appui long sur une touche donne une note longue, un appui bref une note courte. La chanson s’écrit sur une vraie portée, et « Jouer » la fait entendre avec un son de flûte.',
      },
      tuner: {
        title: 'Ramener la note à la maison',
        text: 'Il nomme chaque note jouée. On en choisit une et on guide la bulle dans son anneau : une ligne dit quoi changer, sans aucun chiffre à lire.',
      },
      hold: {
        title: 'Tenir la note jusqu’à ce que le ballon éclate',
        text: 'On joue une note et on la tient. Le ballon grandit tant que la note dure et éclate après une mesure entière.',
      },
      metronome: {
        title: 'De l’escargot au guépard',
        text: 'Cinq animaux, de l’escargot au guépard, donnent la vitesse. Le clic continue pendant qu’une partition est ouverte dans une autre appli.',
      },
      find: {
        title: 'Trouver la note',
        text: 'On fait glisser la note sur sa ligne ou dans son interligne. Dans Écouter, on écrit une courte chanson à l’oreille.',
      },
      tunes: {
        title: 'Encore des chansons à jouer',
        text: 'Notre bibliothèque de chansons en compte {count}, gratuites, des comptines aux chants de Noël, par niveau et par longueur. Elles s’ouvrent dans l’appli, tout comme le fichier MusicXML d’un enseignant.',
      },
      fingers: {
        title: 'Le doigté de chaque note',
        text: 'Chaque note à partir du Do³ sur trois octaves, sur un tableau des clés de la flûte traversière avec les clés à appuyer noircies.',
      },
    },
  },
  who: {
    title: 'Pour les parents et les enseignants de flûte',
    parents: {
      title: 'Parents',
      points: [
        'De grands boutons et presque rien à lire : votre enfant se débrouille sans aide.',
        'Une manche d’un jeu ou un passage d’une chanson prend quelques minutes.',
        'Après un passage, les signes montrent comment ça s’est passé. Aucun score n’est gardé.',
        'Le guide d’entraînement de ce site montre ce que chaque écran fait travailler, et une courte routine à suivre à la maison.',
      ],
      guide: 'Lire le guide d’entraînement',
    },
    teachers: {
      title: 'Enseignants de flûte',
      points: [
        'Choisissez le morceau de la semaine dans la bibliothèque de chansons gratuite, par niveau et par longueur, ou envoyez le vôtre en fichier MusicXML.',
        'Le métronome continue de battre pendant que la méthode est ouverte dans une autre appli.',
        'Le tableau des doigtés est dessiné comme un enseignant dessine les doigtés à la main.',
      ],
      guide: 'Voir comment chaque écran aide à s’entraîner',
      share: 'Partager cette page',
      shareText: 'Flute Assistant : une appli de flûte gratuite pour les enfants qui débutent',
      copied: 'Lien copié',
    },
  },
  access: {
    title: 'Accessibilité',
    items: [
      {
        icon: '🎨',
        title: 'Adaptée aux enfants daltoniens',
        text: 'Chaque note affiche son nom : sur les touches, sous la portée, sur les ballons et dans l’accordeur. La couleur n’est jamais le seul indice.',
      },
      {
        icon: '🔊',
        title: 'En partie prête pour TalkBack',
        text: 'Chaque bouton a un nom, et les lignes des écrans Chansons, Accordeur et Notes sont prévues pour être lues quand elles changent. Lire la portée et les dessins de doigtés demande encore la vue.',
      },
      {
        icon: '🌙',
        title: 'Jour, nuit et à l’horizontale',
        text: 'Un thème de nuit pour s’entraîner le soir, un affichage à l’horizontale pour le téléphone posé sur le pupitre, et un écran qui reste allumé pendant que votre enfant joue.',
      },
    ],
  },
  promises: {
    title: 'Pour les grands',
    items: [
      { icon: '🎁', text: 'Gratuite' },
      { icon: '🚫', text: 'Sans pub' },
      { icon: '🙂', text: 'Sans compte' },
      { icon: '🔒', text: 'Rien n’est enregistré ni envoyé' },
      { icon: '📴', text: 'Hors ligne' },
      { icon: '🧒', text: 'PEGI 3' },
    ],
    privacyLink: 'Lire la politique de confidentialité',
  },
  faq: {
    title: 'Les questions des parents',
    items: [
      {
        q: 'Flute Assistant est-elle gratuite ?',
        a: 'Oui. Elle est gratuite à télécharger et à utiliser, sans pub, sans achats intégrés et sans abonnement.',
      },
      {
        q: 'Pour quel âge ?',
        a: 'Pour les enfants de l’école primaire, environ de 6 à 12 ans, qui commencent la flûte. Des débutants plus âgés s’en servent aussi.',
      },
      {
        q: 'Comment aider mon enfant à s’entraîner ?',
        a: 'Un court entraînement peut suivre un ordre : s’accorder sur le La³, quelques notes longues avec Tenir, écouter le morceau avec « Jouer », le jouer avec « Écoute-moi », puis une manche de Trouver. Le [[guide d’entraînement|guide]] reprend chaque étape et ce qu’elle fait travailler.',
      },
      {
        q: 'Faut-il une vraie flûte ?',
        a: 'Pour certains écrans. Écrire une chanson et la réécouter, les jeux Trouver et Écouter, le métronome et le tableau des doigtés marchent sans. L’accordeur, « Écoute-moi » et les jeux Tenir et Gammes écoutent une vraie flûte.',
      },
      {
        q: 'Avec quelle flûte ça marche ?',
        a: 'Avec la flûte traversière, à partir du Do³ sur trois octaves : la flûte numérique, l’accordeur et le tableau des doigtés couvrent cette tessiture. Le métronome convient à tous les instruments.',
      },
      {
        q: 'Montre-t-elle les doigtés de la flûte ?',
        a: 'Oui. L’écran Doigtés montre chaque note à partir du Do³ sur trois octaves, sur un tableau des clés de la flûte traversière avec les clés à appuyer noircies. L’accordeur montre le doigté de la note qu’on accorde.',
      },
      {
        q: 'Convient-elle aux enfants daltoniens ?',
        a: 'Oui. Chaque note affiche son nom, sur les touches, sous la portée de la flûte, dans l’accordeur, dans Trouver et sur les ballons de Tenir : un enfant qui voit les couleurs autrement n’a jamais à distinguer les notes par la couleur.',
      },
      {
        q: 'Un enfant aveugle peut-il s’en servir ?',
        a: 'En partie. Avec TalkBack, le lecteur d’écran d’Android, chaque bouton a un nom, le métronome marche à l’oreille et les lignes des écrans Chansons, Accordeur et Notes sont prévues pour être lues quand elles changent. Lire la portée et les dessins de doigtés demande la vue : les jeux de notes et le tableau des doigtés sont donc difficiles à utiliser sans elle.',
      },
      {
        q: 'Comment accorder une flûte avec l’appli ?',
        a: 'Ouvrez l’Accordeur, choisissez La³ dans « Accorder » et jouez un La³ long et stable. S’il flotte au-dessus de son anneau, l’accordeur dit de tirer un peu la tête de la flûte ; un appui sur ce conseil affiche quatre images sur l’accord de la flûte. Pour les autres notes, il dit quoi changer, comme tourner la flûte un peu vers l’intérieur. Quand la note rentre à la maison, il dit « Parfait ! ».',
      },
      {
        q: 'Puis-je ajouter mes propres chansons ?',
        a: 'Oui, en fichiers MusicXML (.musicxml ou .mxl). Le plus simple est la [[bibliothèque de chansons]] de ce site : dans l’appli, appuyez sur 📂 sur l’onglet de la chanson, puis sur « Chansons sur le site », appuyez sur une chanson et ouvrez le téléchargement avec Flute Assistant. Pour le fichier d’un enseignant, appuyez plutôt sur « Un fichier du téléphone ». L’appli prend les chansons sur une seule ligne, avec leur armure, leur anacrouse et leurs reprises, et prévient quand un fichier contient quelque chose qu’elle ne sait pas encore écrire. La nouvelle chanson va dans la chanson ouverte et remplace ce qu’elle contenait : ouvrez donc d’abord une chanson vide.',
      },
      {
        q: 'Faut-il internet ?',
        a: 'Non. L’appli marche hors ligne et ne se connecte jamais elle-même à internet. Seule la bibliothèque de chansons, une page de ce site, demande une connexion.',
      },
      {
        q: 'Pourquoi demande-t-elle le micro ?',
        a: 'L’accordeur, « Écoute-moi » et les jeux Tenir et Gammes doivent entendre la flûte. Le son est analysé dans la mémoire du téléphone pendant que votre enfant joue, et il n’est jamais enregistré, conservé ni envoyé nulle part.',
      },
      {
        q: 'Y a-t-il un coin pour les grands ?',
        a: 'Oui : appuyez longuement sur le robot en haut de l’appli. Les crédits s’ouvrent, avec la version de l’appli et un lien vers ce site. Les nouvelles chansons arrivent sur l’écran Chansons, par 📂 sur l’onglet de la chanson.',
      },
      {
        q: 'Existe-t-il une version pour iPhone ou iPad ?',
        a: 'Pas encore. Flute Assistant est pour les téléphones et tablettes Android (Android 7.0 ou plus récent), sur Google Play.',
      },
      {
        q: 'Quelles langues parle-t-elle ?',
        a: 'L’anglais, le croate, l’espagnol, l’italien, l’allemand et le français. Elle suit la langue du téléphone, et le drapeau en haut de l’écran la change.',
      },
    ],
  },
  cta: {
    title: 'Prêts à jouer ?',
    text: 'Téléchargez Flute Assistant gratuitement : la première chanson peut sonner dès aujourd’hui, à la vitesse de l’escargot s’il le faut.',
    qr: 'Sur un ordinateur ? Scannez ce code avec votre téléphone Android pour ouvrir Google Play.',
    qrAlt: 'Code QR qui ouvre Flute Assistant sur Google Play',
  },
  footer: {
    madeBy: 'Fait en Croatie par Bertlab d.o.o.',
    contact: 'Contact',
    privacy: 'Confidentialité',
    home: 'Accueil',
    playTrademark: 'Google Play et le logo Google Play sont des marques de Google LLC.',
    robot:
      'Le robot Android est reproduit ou modifié à partir d’une œuvre créée et partagée par Google, et utilisé selon les conditions de la licence Creative Commons 3.0 Attribution.',
  },
  privacy: {
    title: 'Politique de confidentialité de Flute Assistant',
    description: 'Comment Flute Assistant et ce site traitent les données : l’appli ne collecte rien, et rien ne quitte votre appareil.',
    back: 'Retour à Flute Assistant',
  },
  tunes: {
    title: 'Bibliothèque de chansons',
    metaTitle: 'Partitions de flûte gratuites pour débutants',
    description:
      'Des chansons faciles à la flûte pour débutants, {count} en tout : comptines, l’Ode à la joie et d’autres thèmes célèbres, chants de Noël et cantiques, par niveau et par longueur.',
    lead: 'Des partitions de flûte gratuites pour débutants : comptines, chansons populaires, thèmes classiques célèbres et chants de Noël, en fichiers MusicXML. Appuyez sur une chanson et ouvrez-la avec l’appli : elle va dans la chanson ouverte.',
    how: 'Si le téléphone ne propose pas Flute Assistant pour une chanson, appuyez dans l’appli sur 📂 sur l’onglet de la chanson, puis sur « Un fichier du téléphone », et choisissez la chanson dans Téléchargements. « Chansons sur le site », dans le même panneau, vous ramène ici.',
    levelLabel: 'Difficulté',
    lengthLabel: 'Longueur',
    all: 'Toutes',
    lengths: ['Courte', 'Moyenne', 'Longue'],
    levelSpoken: 'Difficulté {n} sur 3',
    lengthSpoken: ['courte', 'de longueur moyenne', 'longue'],
    noun: { one: 'chanson', other: 'chansons' },
    nounOf: { one: 'chanson', other: 'chansons' },
    countAll: '{total} {noun}',
    countSome: '{n} sur {total} {noun}',
    jump: 'Aller à une lettre',
    empty: 'Aucune chanson ne correspond à ce choix. Essayez « Toutes ».',
    scales: {
      jump: 'Gammes et arpèges ↓',
      title: 'Gammes et arpèges',
      lead: 'Ouvrez-en une dans l’appli et appuyez sur « Écoute-moi ». Chacune est réglée à la vitesse que les examens par niveaux proposent pour son niveau.',
      grade: 'Niveau {n}',
      scale: 'Gamme',
      arpeggio: 'Arpège',
      tongued: 'détaché',
      slurred: 'lié',
      octave: 'une octave',
      twelfth: 'une douzième',
      twoOctaves: 'deux octaves',
      major: 'majeur',
      minor: 'mineur',
      natural: 'naturel',
      harmonic: 'harmonique',
      melodic: 'mélodique',
      chromatic: 'Gamme chromatique sur {note}',
      dominantSeventh: 'Septième de dominante en {Note} majeur',
      diminishedSeventh: 'Septième diminuée sur {note}',
    },
  },
  guide: guideFr,
  suggest: { text: 'Cette page existe aussi en français.', open: 'La lire en français', dismiss: 'Non merci' },
  notFound: {
    title: 'Page introuvable',
    text: 'Cette page s’est envolée comme une note soufflée trop fort. On vous ramène à l’accueil.',
    home: 'Aller à l’accueil',
  },
  app: {
    description:
      'Une appli Android gratuite pour les enfants de l’école primaire qui apprennent la flûte, avec une flûte numérique, un métronome, un accordeur de flûte, des jeux de lecture de notes et un tableau des doigtés de flûte.',
    features: [
      'Flûte numérique avec sept touches de notes et quatre boutons d’octave, à partir du Do³ sur trois octaves, avec dièses, bémols et liaisons, qui écrit la chanson sur une portée et la fait entendre avec le son d’une vraie flûte',
      'Écoute-moi : écoute en mesure une chanson jouée sur une vraie flûte, donne une étoile pour chaque note juste et dit quoi changer',
      'Métronome à cinq vitesses d’animaux, de deux à six temps par mesure',
      'Accordeur de flûte avec conseils, doigtés et un guide pour s’accorder, sans chiffres',
      'Quatre jeux de notes : Trouver (placer la note nommée sur la portée en clé de sol), Écouter (écrire une courte chanson à l’oreille), Tenir (tenir une note longue à la flûte jusqu’à ce qu’un ballon éclate) et Gammes (jouer de mémoire une gamme ou un arpège)',
      'Bibliothèque de chansons : des chansons gratuites sur le site qui s’ouvrent dans l’appli ; les fichiers MusicXML du téléphone s’ouvrent aussi',
      'Tableau des doigtés : chaque note à partir du Do³ sur trois octaves, avec toutes les clés de la flûte traversière',
      'La couleur n’est jamais le seul indice : chaque note affiche son nom, pour les enfants daltoniens ; en partie prête pour TalkBack (chaque bouton a un nom, les lignes des écrans Chansons, Accordeur et Notes sont prévues pour être lues)',
      'L’écran reste allumé pendant que l’enfant joue',
      'Sans pub, sans compte, aucune donnée collectée, hors ligne',
    ],
    accessibility:
      'Chaque note affiche son nom : la couleur n’est donc jamais le seul indice pour les enfants daltoniens. Avec TalkBack, chaque bouton a un nom et les lignes des écrans Chansons, Accordeur et Notes sont prévues pour être lues ; lire la portée et les dessins de doigtés demande la vue.',
  },
};
