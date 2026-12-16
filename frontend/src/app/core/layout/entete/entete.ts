import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

import { SessionService } from '../../auth/session.service';
import { CompteurNotificationsService } from '../../notifications/compteur-notifications.service';

@Component({
  selector: 'app-entete',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './entete.html',
  styleUrl: './entete.scss',
})
export class Entete {
  protected readonly session = inject(SessionService);
  protected readonly compteur = inject(CompteurNotificationsService);
}
