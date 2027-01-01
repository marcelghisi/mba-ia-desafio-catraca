import { openPage } from './testing/page';
import { organizer } from './testing/accounts';

describe('rotas', () => {
  it('abre a vitrine em /', async () => {
    const page = await openPage('/');

    expect(page.text()).toContain('Eventos');
  });

  it.each(['/nao-existe', '/organizer/nao-existe'])('mostra o aviso em %s', async (url) => {
    const page = await openPage(url, organizer);

    expect(page.text()).toContain('Página não encontrada');
  });
});
