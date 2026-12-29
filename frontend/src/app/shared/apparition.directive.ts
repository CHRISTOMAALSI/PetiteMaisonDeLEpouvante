import { DestroyRef, Directive, ElementRef, inject, OnInit } from '@angular/core';

/**
 * Fait apparaître un bloc en fondu quand il entre dans l'écran, une seule fois.
 * Sans IntersectionObserver (vieux navigateur), le bloc est affiché tout de suite : le contenu n'est jamais caché.
 * Les utilisateurs qui demandent moins de mouvement voient le bloc sans animation (styles globaux).
 */
@Directive({
  selector: '[appApparition]',
  host: { class: 'apparition' },
})
export class ApparitionDirective implements OnInit {
  private readonly element = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly destroyRef = inject(DestroyRef);

  ngOnInit(): void {
    if (typeof IntersectionObserver === 'undefined') {
      this.element.classList.add('visible');
      return;
    }
    const observateur = new IntersectionObserver(
      (entrees) => {
        if (entrees.some((e) => e.isIntersecting)) {
          this.element.classList.add('visible');
          observateur.disconnect();
        }
      },
      { threshold: 0.15 },
    );
    observateur.observe(this.element);
    this.destroyRef.onDestroy(() => observateur.disconnect());
  }
}
