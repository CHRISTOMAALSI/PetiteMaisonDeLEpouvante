import { ARTICLES, Article, minutesDeLecture, trouverArticle } from './articles';

describe('Articles (US14)', () => {
  it('ont chacun un identifiant unique, utilisable dans une adresse', () => {
    const slugs = ARTICLES.map((a) => a.slug);

    expect(new Set(slugs).size).toBe(slugs.length);
    slugs.forEach((s) => expect(s).toMatch(/^[a-z0-9]+(-[a-z0-9]+)*$/));
  });

  it('sont rangés du plus récent au plus ancien', () => {
    const dates = ARTICLES.map((a) => a.date);

    expect([...dates].sort().reverse()).toEqual(dates);
  });

  it('retrouve un article par son identifiant, et rien pour un identifiant inconnu', () => {
    expect(trouverArticle('notre-histoire')?.titre).toContain('notre histoire');
    expect(trouverArticle('inconnu')).toBeUndefined();
  });

  it('estime la durée de lecture à 200 mots par minute, une minute au moins', () => {
    const article = (mots: number): Article => ({
      ...ARTICLES[0],
      chapo: '',
      corps: [{ paragraphes: [Array(mots).fill('mot').join(' ')] }],
    });

    expect(minutesDeLecture(article(10))).toBe(1);
    expect(minutesDeLecture(article(600))).toBe(3);
  });
});
