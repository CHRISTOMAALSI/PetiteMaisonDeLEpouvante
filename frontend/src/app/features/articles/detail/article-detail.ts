import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';

import { Illustration } from '../../../shared/illustration/illustration';
import { ARTICLES, minutesDeLecture, trouverArticle } from '../articles';

/** US14 : lecture d'un article, accessible à tout internaute. */
@Component({
  selector: 'app-article-detail',
  imports: [DatePipe, RouterLink, Illustration],
  templateUrl: './article-detail.html',
  styleUrl: './article-detail.scss',
})
export class ArticleDetail {
  /** Lu dans l'adresse /articles/:slug */
  readonly slug = input.required<string>();

  protected readonly article = computed(() => trouverArticle(this.slug()));
  protected readonly minutes = computed(() => {
    const article = this.article();
    return article ? minutesDeLecture(article) : 0;
  });
  /** Trois autres articles à lire ensuite */
  protected readonly suggestions = computed(() =>
    ARTICLES.filter((a) => a.slug !== this.slug()).slice(0, 3),
  );

  constructor() {
    const titre = inject(Title);
    // Titre de l'onglet : celui de l'article (utile aux lecteurs d'écran et aux favoris)
    effect(() => {
      const article = this.article();
      titre.setTitle(
        `${article?.titre ?? 'Article introuvable'} | La Petite Maison de l'Épouvante`,
      );
    });
  }
}
