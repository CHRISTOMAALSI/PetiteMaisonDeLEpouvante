import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { ApparitionDirective } from './apparition.directive';

@Component({
  imports: [ApparitionDirective],
  template: `<section appApparition>Bloc</section>`,
})
class Hote {}

describe('ApparitionDirective', () => {
  afterEach(() => vi.unstubAllGlobals());

  function afficher(): HTMLElement {
    const fixture = TestBed.createComponent(Hote);
    fixture.detectChanges();
    return fixture.nativeElement.querySelector('section');
  }

  it('affiche le bloc quand il entre dans l’écran, puis cesse d’observer', () => {
    let rappel: (entrees: Partial<IntersectionObserverEntry>[]) => void = () => undefined;
    const disconnect = vi.fn();
    vi.stubGlobal(
      'IntersectionObserver',
      class {
        constructor(r: typeof rappel) {
          rappel = r;
        }
        observe = vi.fn();
        disconnect = disconnect;
      },
    );
    const bloc = afficher();

    expect(bloc.classList).toContain('apparition');
    expect(bloc.classList).not.toContain('visible');
    rappel([{ isIntersecting: false }]);
    expect(bloc.classList).not.toContain('visible');
    rappel([{ isIntersecting: true }]);
    expect(bloc.classList).toContain('visible');
    expect(disconnect).toHaveBeenCalled();
  });

  it('affiche le bloc tout de suite si le navigateur ne gère pas IntersectionObserver', () => {
    vi.stubGlobal('IntersectionObserver', undefined);

    expect(afficher().classList).toContain('visible');
  });
});
