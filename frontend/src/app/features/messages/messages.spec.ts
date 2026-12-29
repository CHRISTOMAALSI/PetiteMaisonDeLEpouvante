import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { CompteurNotificationsService } from '../../core/notifications/compteur-notifications.service';
import { echec, uneConversation, unMessage } from '../../../testing/donnees';
import { TrocApiService } from '../annonces/troc-api.service';
import { INTERVALLE_MESSAGES_MS, Messages } from './messages';

describe('Messages', () => {
  const api = {
    conversations: vi.fn(),
    conversation: vi.fn(),
    repondre: vi.fn(),
    urlPhoto: (id: string) => `/photos/${id}`,
  };
  const compteur = { rafraichirMessages: vi.fn() };

  const fil = (modif = {}) => ({
    conversation: uneConversation(modif),
    messages: [
      unMessage({ id: 'm1', texte: 'Toujours disponible ?' }),
      unMessage({ id: 'm2', auteur: 'lucie', deMoi: false, texte: 'Oui, passez samedi !' }),
    ],
  });

  beforeEach(() => {
    vi.clearAllMocks();
    api.conversations.mockReturnValue(
      of([uneConversation({ nonLus: 2 }), uneConversation({ id: 'c2', correspondant: 'marc' })]),
    );
    api.conversation.mockReturnValue(of(fil()));
    TestBed.configureTestingModule({
      imports: [Messages],
      providers: [
        provideRouter([]),
        { provide: TrocApiService, useValue: api },
        { provide: CompteurNotificationsService, useValue: compteur },
      ],
    });
  });

  afterEach(() => vi.useRealTimers());

  async function afficher(conversation?: string) {
    const fixture = TestBed.createComponent(Messages);
    if (conversation) {
      fixture.componentRef.setInput('conversation', conversation);
    }
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  async function ecrire(fixture: Awaited<ReturnType<typeof afficher>>['fixture'], texte: string) {
    const champ = (fixture.nativeElement as HTMLElement).querySelector(
      '#texte',
    ) as HTMLTextAreaElement;
    champ.value = texte;
    champ.dispatchEvent(new Event('input'));
    champ.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));
    await fixture.whenStable();
  }

  it('liste les conversations avec l’annonce, l’autre membre et les non-lus, sans fil choisi', async () => {
    const { page } = await afficher();
    const liens = page.querySelectorAll('.liste a');

    expect(liens).toHaveLength(2);
    expect(liens[0].textContent).toContain('lucie');
    expect(liens[0].textContent).toContain('Figurine de Nosferatu');
    expect(liens[0].querySelector('.badge')?.textContent).toContain('2 non lus');
    expect(liens[1].querySelector('.badge')).toBeNull();
    expect(page.querySelector('.choisir')).not.toBeNull();
    expect(api.conversation).not.toHaveBeenCalled();
  });

  it('invite à parcourir les annonces quand il n’y a aucune conversation', async () => {
    api.conversations.mockReturnValue(of([]));

    expect((await afficher()).page.querySelector('.vide a')?.getAttribute('href')).toBe(
      '/annonces',
    );
  });

  it('affiche le fil choisi, marque la conversation comme lue et met à jour la pastille', async () => {
    const { page } = await afficher('c1');
    const messages = page.querySelectorAll('.messages li');

    expect(api.conversation).toHaveBeenCalledWith('c1');
    expect(page.querySelector('#titre-fil')?.textContent).toContain('lucie');
    expect(page.querySelector('.sujet a')?.getAttribute('href')).toBe('/annonces/a1');
    expect(messages).toHaveLength(2);
    expect(messages[0].classList).toContain('de-moi');
    expect(messages[1].textContent).toContain('Oui, passez samedi !');
    expect(page.querySelector('.liste a.active')?.getAttribute('aria-current')).toBe('page');
    expect(page.querySelector('.liste a.active .badge')).toBeNull();
    expect(compteur.rafraichirMessages).toHaveBeenCalled();
  });

  it('envoie une réponse avec Entrée et l’ajoute au fil', async () => {
    api.repondre.mockReturnValue(of(unMessage({ id: 'm3', texte: 'Parfait, à samedi' })));
    const { fixture, page } = await afficher('c1');

    await ecrire(fixture, '  Parfait, à samedi  ');

    expect(api.repondre).toHaveBeenCalledWith('c1', 'Parfait, à samedi');
    expect(page.querySelectorAll('.messages li')).toHaveLength(3);
    expect((page.querySelector('#texte') as HTMLTextAreaElement).value).toBe('');

    // Et avec le bouton « Envoyer »
    const champ = page.querySelector('#texte') as HTMLTextAreaElement;
    champ.value = 'Je confirme';
    champ.dispatchEvent(new Event('input'));
    (page.querySelector('form.reponse') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    expect(api.repondre).toHaveBeenLastCalledWith('c1', 'Je confirme');
  });

  it('n’envoie pas un message vide, et Maj + Entrée ne l’envoie pas', async () => {
    const { fixture, page } = await afficher('c1');
    await ecrire(fixture, '   ');
    const champ = page.querySelector('#texte') as HTMLTextAreaElement;
    champ.value = 'Bonjour';
    champ.dispatchEvent(new Event('input'));
    champ.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', shiftKey: true }));

    expect(api.repondre).not.toHaveBeenCalled();
  });

  it('affiche le refus du serveur, et ferme la conversation si l’annonce n’est plus disponible', async () => {
    const { fixture, page } = await afficher('c1');

    api.repondre.mockReturnValue(
      echec(400, { erreurs: { texte: 'les coordonnées sont interdites dans un message' } }),
    );
    await ecrire(fixture, 'Mon numéro : 06 12 34 56 78');
    expect(page.querySelector('#erreur-texte')?.textContent).toContain('coordonnées');

    api.repondre.mockReturnValue(echec(409));
    api.conversation.mockReturnValue(of(fil({ ouverte: false })));
    await ecrire(fixture, 'Encore là ?');
    expect(page.querySelector('#texte')).toBeNull();
    expect(page.querySelector('.ferme')?.textContent).toContain('clôturée ou retirée');
    expect(page.textContent).toContain("L'annonce n'est plus disponible");
  });

  it('montre une conversation fermée sans zone de réponse ni lien vers l’annonce', async () => {
    api.conversation.mockReturnValue(of(fil({ ouverte: false })));
    const { page } = await afficher('c1');

    expect(page.querySelector('#texte')).toBeNull();
    expect(page.querySelector('.sujet a')).toBeNull();
    expect(page.querySelector('.ferme')).not.toBeNull();
  });

  it('indique une conversation introuvable', async () => {
    api.conversation.mockReturnValue(echec(404));

    expect((await afficher('inconnue')).page.querySelector('#titre-fil')?.textContent).toContain(
      'Conversation indisponible',
    );
  });

  it('interroge le serveur régulièrement tant que la page est visible', async () => {
    vi.useFakeTimers();
    const fixture = TestBed.createComponent(Messages);
    fixture.componentRef.setInput('conversation', 'c1');
    fixture.detectChanges();
    expect(api.conversations).toHaveBeenCalledTimes(1);

    vi.advanceTimersByTime(INTERVALLE_MESSAGES_MS);
    expect(api.conversations).toHaveBeenCalledTimes(2);
    expect(api.conversation).toHaveBeenCalledTimes(2);

    // Onglet caché : plus d'appel
    vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden');
    vi.advanceTimersByTime(INTERVALLE_MESSAGES_MS * 3);
    expect(api.conversations).toHaveBeenCalledTimes(2);

    fixture.destroy();
  });
});
