import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { PiedDePage } from './pied-de-page';

describe('PiedDePage', () => {
  it('propose les liens principaux et rappelle que les paiements sont simulés', async () => {
    TestBed.configureTestingModule({ imports: [PiedDePage], providers: [provideRouter([])] });
    const fixture = TestBed.createComponent(PiedDePage);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    const liens = [...el.querySelectorAll('nav a')].map((a) => a.getAttribute('href'));
    expect(liens).toEqual(['/boutique', '/annonces', '/articles', '/publier']);
    expect(el.querySelector('.mentions')?.textContent).toContain('paiements sont simulés');
    expect(el.querySelector('.mentions')?.textContent).toContain(String(new Date().getFullYear()));
  });
});
