import { Pipe, PipeTransform } from '@angular/core';

const FORMAT = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' });

/** Prix reçu en centimes (format de l'API), affiché en euros : 14990 donne « 149,90 € ». */
@Pipe({ name: 'euros' })
export class EurosPipe implements PipeTransform {
  transform(centimes: number | null | undefined): string {
    return centimes === null || centimes === undefined ? '' : FORMAT.format(centimes / 100);
  }
}
