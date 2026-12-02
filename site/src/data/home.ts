// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The home page's cards for the screens after Listen to me (layout 1, the user's pick of 2026-12-02): each shows its
// Play picture (src/data/store.ts), says what it practises in the guide's own skill names and links to its card of the
// guide. The words are `screens` in src/i18n/<lang>.ts.
import type { GuideCardId, GuideSkill } from './guide';
import type { StoreShotId } from './store';

export type HomeCardId = 'write' | 'tuner' | 'hold' | 'metronome' | 'find' | 'fingers' | 'tunes';

export interface HomeCard {
  id: HomeCardId;
  shot: StoreShotId;
  guide: GuideCardId;
  skills: GuideSkill[];
  /** A second link, to the website's tune library. */
  library?: true;
}

/** In the store pictures' order. */
export const homeCards: readonly HomeCard[] = [
  { id: 'write', shot: 'write', guide: 'write', skills: ['reading', 'lengths'] },
  { id: 'tuner', shot: 'tuner', guide: 'which', skills: ['intune'] },
  { id: 'hold', shot: 'hold', guide: 'hold', skills: ['tone'] },
  { id: 'metronome', shot: 'metronome', guide: 'ring', skills: ['beat'] },
  { id: 'find', shot: 'find', guide: 'find', skills: ['reading', 'ear'] },
  { id: 'fingers', shot: 'fingers', guide: 'chart', skills: ['fingerings'] },
  { id: 'tunes', shot: 'tunes', guide: 'books', skills: ['piece'], library: true },
];
