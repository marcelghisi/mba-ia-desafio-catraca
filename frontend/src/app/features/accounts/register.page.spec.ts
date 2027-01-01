import { openPage } from '../../testing/page';
import { participant } from '../../testing/accounts';

describe('cadastro', () => {
  const values = { name: 'Ana', email: 'ana@example.com', password: 'x' };

  const register = async (status: number, body: object) => {
    const page = await openPage('/register');
    page.submit(values);
    const request = page.server.expectOne({ method: 'POST', url: '/api/internal/accounts' });
    expect(request.request.body).toEqual(values);
    request.flush(body, { status, statusText: 'Resposta' });
    await page.settle();
    return page;
  };

  it('leva ao login com aviso de conta criada, sem entrar', async () => {
    const page = await register(201, participant);

    expect(page.path()).toBe('/login');
    expect(page.text()).toContain('Conta criada.');
    expect(page.session.user()).toBeNull();
  });

  it('mostra cada erro junto do próprio campo', async () => {
    const page = await register(422, {
      error: 'invalid_request',
      fields: [
        { field: 'name', code: 'required' },
        { field: 'email', code: 'malformed' },
        { field: 'password', code: 'too_long' },
      ],
    });

    expect(page.path()).toBe('/register');
    expect(page.errorOf('name')).toBe('Informe o nome.');
    expect(page.errorOf('email')).toBe('Informe um e-mail válido, como nome@exemplo.com.');
    expect(page.errorOf('password')).toBe('Use uma senha mais curta.');
  });

  it('aponta o e-mail que já tem conta', async () => {
    const page = await register(409, { error: 'email_already_registered' });

    expect(page.path()).toBe('/register');
    expect(page.errorOf('email')).toBe('Este e-mail já tem uma conta.');
    expect(page.errorOf('name')).toBeUndefined();
  });

  it('mostra o aviso geral em falha inesperada', async () => {
    const page = await register(500, { error: 'internal_error' });

    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
  });
});
