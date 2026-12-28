import { EurosPipe } from './euros.pipe';

describe('EurosPipe', () => {
  const pipe = new EurosPipe();

  it('affiche des centimes en euros, au format français', () => {
    expect(pipe.transform(14990).replace(/\s/g, ' ')).toBe('149,90 €');
    expect(pipe.transform(1).replace(/\s/g, ' ')).toBe('0,01 €');
    expect(pipe.transform(1_000_000).replace(/\s/g, ' ')).toBe('10 000,00 €');
  });

  it('n’affiche rien sans prix', () => {
    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform(undefined)).toBe('');
  });
});
