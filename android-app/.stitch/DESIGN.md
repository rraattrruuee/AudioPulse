---
name: "CH720N Pulse — Design System"
description: "Système de design Material 3 / Jetpack Compose pour CH720N Pulse, compagnon Android instantané sur Pixel 10 Pro pour casque Sony WH-CH720N via Bluetooth Classic RFCOMM (Tandem v2)."
---

## Overview

**CH720N Pulse** est un utilitaire Android natif conçu pour les utilisateurs avancés sur Pixel 10 Pro qui exigent un contrôle matériel instantané de leur casque **WH-CH720N** sans la latence ni la lourdeur des applications constructeurs classiques.

Le style visuel adopte le langage **Material 3 (Material You)** et **Jetpack Compose** : hiérarchie tonale nette par empilement de surfaces, typographie géométrique haute lisibilité, cibles tactiles généreuses adaptées à l'ergonomie à une main, et télémétrie technique monospace pour le protocole **Tandem v2** sur RFCOMM. L'interface privilégie le mode clair haute clarté en usage courant (avec jetons complets pour le mode sombre système et le volet de notifications Android).

### Correspondance Jetpack Compose / Material 3

- **Conteneurs principaux** : `Surface` et `ElevatedCard` / `Card` avec `tonalElevation` plutôt que des ombres portées lourdes.
- **Contrôles immédiats** : `SingleChoiceSegmentedButtonRow` et `FilledTonalButton` pour la bascule instantanée (*Réduction de bruit*, *Son ambiant*, *Désactivé*).
- **Réglages continus** : `Slider` Material 3 avec indicateur d'étape actif et retour haptique simulé.
- **Navigation et feuilles** : `NavigationBar` à 3 destinations maximum ou `ModalBottomSheet` pour l'accès instantané depuis la tuile rapide.
- **Intégration Android** : `Notification.MediaStyle` / `ForegroundService` persistant et `TileService` dans les Paramètres rapides Pixel.

## Colors

La palette s'articule autour d'un bleu cobalt technique (`#004394` / `#005AC1`) évoquant la précision Bluetooth RFCOMM, associé à des surfaces neutres légèrement teintées (`#F9F9FF` à `#E1E2EB`) pour créer une profondeur par paliers tonaux sans bordures superflues. Les états de connexion utilisent des jetons sémantiques dédiés (vert émeraude pour *Tandem v2 • Connecté*, ambre pour la reconnexion, rouge pour la déconnexion).

```yaml
colors:
  success: "#146C2E"
  on-success: "#FFFFFF"
  success-container: "#C4EED0"
  on-success-container: "#072711"
  warning: "#8C5000"
  on-warning: "#FFFFFF"
  warning-container: "#FFDCC2"
  on-warning-container: "#2D1600"
  light:
    primary: "#004394"
    on-primary: "#FFFFFF"
    primary-container: "#005AC1"
    on-primary-container: "#FFFFFF"
    secondary: "#4B5E87"
    on-secondary: "#FFFFFF"
    secondary-container: "#D8E2FF"
    on-secondary-container: "#1B3055"
    tertiary: "#7C2D00"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#FFDBCD"
    on-tertiary-container: "#360F00"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#410002"
    background: "#F9F9FF"
    on-background: "#191B22"
    surface: "#F9F9FF"
    surface-dim: "#D8D9E2"
    surface-bright: "#F9F9FF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F2F3FC"
    surface-container: "#EDEDF6"
    surface-container-high: "#E7E7F1"
    surface-container-highest: "#E1E2EB"
    on-surface: "#191B22"
    surface-variant: "#DEE2F1"
    on-surface-variant: "#424753"
    outline: "#727784"
    outline-variant: "#C2C6D5"
    inverse-surface: "#2E3037"
    inverse-on-surface: "#EFF0F9"
    inverse-primary: "#ADC6FF"
  dark:
    primary: "#ADC6FF"
    on-primary: "#002E69"
    primary-container: "#005AC1"
    on-primary-container: "#FFFFFF"
    secondary: "#B3C6F5"
    on-secondary: "#1B3055"
    secondary-container: "#354970"
    on-secondary-container: "#D8E2FF"
    tertiary: "#FFB596"
    on-tertiary: "#581E00"
    tertiary-container: "#7C2E00"
    on-tertiary-container: "#FFDBCD"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#11131A"
    on-background: "#E1E2EB"
    surface: "#11131A"
    surface-dim: "#11131A"
    surface-bright: "#373940"
    surface-container-lowest: "#0C0E14"
    surface-container-low: "#191B22"
    surface-container: "#1D2026"
    surface-container-high: "#272A31"
    surface-container-highest: "#32353C"
    on-surface: "#E1E2EB"
    surface-variant: "#424753"
    on-surface-variant: "#C2C6D5"
    outline: "#8C909E"
    outline-variant: "#424753"
    inverse-surface: "#E1E2EB"
    inverse-on-surface: "#2E3037"
    inverse-primary: "#015AC1"
```

## Typography

La hiérarchie typographique associe **Red Hat Display** pour les titres et métriques d'impact, **Radio Canada Big** pour l'ensemble du corps de texte et des libellés de commandes Material 3, et **Spline Sans Mono** pour les données brutes du protocole Tandem v2 (latence RFCOMM, trames hexadécimales, version firmware, dB d'égaliseur). Les valeurs numériques utilisent systématiquement `tabular-nums`.

```yaml
typography:
  display-lg:
    fontFamily: "Red Hat Display"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 44px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Red Hat Display"
    fontSize: 30px
    fontWeight: 700
    lineHeight: 36px
    letterSpacing: -0.25px
  headline-lg:
    fontFamily: "Red Hat Display"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 32px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Red Hat Display"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: 0px
  title-md:
    fontFamily: "Radio Canada Big"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  title-sm:
    fontFamily: "Radio Canada Big"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  body-md:
    fontFamily: "Radio Canada Big"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0.15px
  body-sm:
    fontFamily: "Radio Canada Big"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0.2px
  label-lg:
    fontFamily: "Radio Canada Big"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  label-sm:
    fontFamily: "Radio Canada Big"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.4px
  mono-md:
    fontFamily: "Spline Sans Mono"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 18px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "Spline Sans Mono"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Conçu pour un affichage mobile natif **390×884 px** (Pixel 10 Pro), l'espacement suit une grille stricte sur un pas de base de **4 px** (multiples de 4 et 8 px). Les marges horizontales de page sont fixées à `16px`, et les contrôles critiques (bascule ANC, curseur ambiant, préréglages EQ) sont positionnés dans la zone basse accessible au pouce dès que la densité le permet.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 24px
  page-margin: 16px
```

## Elevation & Depth

L'élévation suit strictement la hiérarchie tonale Material 3 plutôt que des ombres portées :
- Le fond de page utilise `surface` (`#F9F9FF`).
- Les cartes standard utilisent `surface-container-low` (`#F2F3FC`) ou `surface-container` (`#EDEDF6`).
- Les contrôles actifs, barres de navigation et feuilles modales utilisent `surface-container-high` (`#E7E7F1`) ou `surface-container-highest` (`#E1E2EB`).
- Les bordures `outline-variant` (`1px`) ne servent que pour les séparateurs discrets, les curseurs de diagnostic et les états inactifs de boutons segmentés.

## Shapes

La géométrie reprend les rayons généreux de Material 3 Expressive sur Pixel : cartes en `16px` (`lg`), feuilles et notifications en `24px` (`xl`), boutons et tuiles rapides en pilule complète (`9999px` / `full`) ou `16px` pour les blocs tactiles larges.

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 16px
  lg: 20px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Chaque retour d'interaction traduit la réactivité instantanée du lien RFCOMM : les changements d'état (bascule ANC, sélection de preset EQ, activation de tuile) s'exécutent en `100ms` sans rebond excessif. Les feuilles et tiroirs entrent avec une décélération franche (`220ms`) et sortent plus vite (`140ms`).

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.05, 0.7, 0.1, 1)
  surface-exit:
    duration: 140ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Ton** : Technique, direct, sans emphase marketing. Zéro phrase d'accroche superflue.
- **Casse** : Casse de phrase (*Sentence case*) sur tous les titres, boutons et libellés français (*Réduction de bruit*, *Son ambiant*, *Désactivé*, *Connexion stable*).
- **Terminologie fixe** : Toujours `WH-CH720N`, `Tandem v2 • Connecté`, `Réduction de bruit`, `Son ambiant`, `Désactivé`, `Qualité sonore`, `Connexion stable`, `Basse latence (bêta)`.
- **Actions** : Verbes à l'infinitif ou noms d'action directs (*Ouvrir une app*, *Lampe torche*, *Ne pas déranger*, *Tester le lien RFCOMM*).
- **Données techniques** : Toujours afficher les unités exactes (`ms`, `%`, `dB`, `kHz`, `AAC`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **List** → `@components/list.html` — `list-single`, `list-two-line`, `list-leading-icon`, `list-trailing-action`, `list-interactive`, `list-interactive-2`
- **Slider** → `@components/slider.html` — `slider-continuous`, `slider-discrete`, `slider-range`
- **Toggle** → `@components/toggle.html` — `toggle-standard`, `toggle-label`, `toggle-description`
