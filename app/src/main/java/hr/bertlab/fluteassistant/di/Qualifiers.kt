// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.di

import javax.inject.Qualifier

/** The folder the shelf's book files are kept in, `files/books` (`FileBookStore`). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BooksDir

/** The dispatcher for disk work, never the main thread's. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** A scope that lives as long as the app, for work no screen may cut short: a book being saved. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
