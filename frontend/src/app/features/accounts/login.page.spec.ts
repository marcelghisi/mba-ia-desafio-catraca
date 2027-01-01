import { HttpParams } from '@angular/common/http';
import { openPage } from '../../testing/page';
import { organizer, participant } from '../../testing/accounts';
import { Account } from '../../core/session.service';

describe('login', () => {
  const enter = async (url: string, user: Account) => {
    const page = await openPage(url);
    page.submit({ email: user.email, password: 'a&b=c+d' });
    const request = page.server.expectOne({ method: 'POST', url: '/api/internal/session' });
    request.flush({ authenticated: true, user });
    await page.settle();
    return { page, request: request.request };
  };

  it('envia o formulário e leva o organizador à área dele', async () => {
    const { page, request } = await enter('/login', organizer);

    expect(request.serializeBody()).toBe('email=organizador1@example.com&password=a%26b=c%2Bd');
    expect(request.body).toBeInstanceOf(HttpParams);
    expect(page.session.user()).toEqual(organizer);
    expect(page.path()).toBe('/organizer');
  });

  it('leva o participante à página inicial', async () => {
    const { page } = await enter('/login', participant);

    expect(page.path()).toBe('/');
  });

  it('volta ao endereço pedido antes do login', async () => {
    const { page } = await enter('/login?returnUrl=%2Forganizer%3Fx%3D1', organizer);

    expect(page.path()).toBe('/organizer?x=1');
  });

  it.each(['https://outro.example.com', '//outro.example.com', '/\\outro.example.com'])(
    'ignora endereço de retorno externo: %s',
    async (external) => {
      const { page } = await enter(`/login?returnUrl=${encodeURIComponent(external)}`, participant);

      expect(page.path()).toBe('/');
    },
  );

  it.each([
    [401, 'invalid_credentials', 'E-mail ou senha incorretos.'],
    [500, 'internal_error', 'Algo deu errado. Tente de novo.'],
  ])('mostra a mensagem do erro %i', async (status, error, message) => {
    const page = await openPage('/login');

    page.submit({ email: organizer.email, password: 'errada' });
    page.server
      .expectOne({ method: 'POST', url: '/api/internal/session' })
      .flush({ error }, { status, statusText: 'Erro' });
    await page.settle();

    expect(page.path()).toBe('/login');
    expect(page.text()).toContain(message);
    expect(page.session.user()).toBeNull();
  });
});
