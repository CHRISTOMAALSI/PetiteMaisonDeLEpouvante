import { DatePipe } from '@angular/common';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ApparitionDirective } from '../../../shared/apparition.directive';
import { Illustration } from '../../../shared/illustration/illustration';
import { ARTICLES, minutesDeLecture } from '../articles';

/** US14 : liste des actualités et articles de fond, du plus récent au plus ancien. */
@Component({
  selector: 'app-articles-liste',
  imports: [DatePipe, RouterLink, Illustration, ApparitionDirective],
  templateUrl: './articles-liste.html',
  styleUrl: './articles-liste.scss',
})
export class ArticlesListe {
  protected readonly articles = ARTICLES;
  protected readonly minutes = minutesDeLecture;
}
