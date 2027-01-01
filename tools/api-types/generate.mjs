// Generates one TypeScript file per OpenAPI file in api/. With --check, only compares and fails if any is stale.
import { mkdir, readdir, readFile, writeFile } from 'node:fs/promises';
import openapiTS, { astToString } from 'openapi-typescript';

const SOURCE = new URL('../../api/', import.meta.url);
const TARGET = new URL('../../frontend/src/app/api/', import.meta.url);
const HEADER = '// Gerado por tools/api-types a partir de api/. Não edite à mão.\n\n';

const check = process.argv.includes('--check');
const expected = new Map();
for (const file of (await readdir(SOURCE)).filter((name) => name.endsWith('.yaml'))) {
  const types = astToString(await openapiTS(new URL(file, SOURCE)));
  expected.set(file.replace('.yaml', '.api.ts'), HEADER + types);
}

if (check) {
  const present = await readdir(TARGET).catch(() => []);
  const stale = present.filter((name) => !expected.has(name));
  for (const [name, content] of expected) {
    const current = await readFile(new URL(name, TARGET), 'utf8').catch(() => '');
    if (current !== content) stale.push(name);
  }
  if (stale.length > 0) {
    console.error(`Tipos desatualizados: ${stale.join(', ')}. Rode: npm run generate --prefix tools/api-types`);
    process.exit(1);
  }
  console.log(`Tipos atualizados: ${[...expected.keys()].join(', ')}`);
} else {
  await mkdir(TARGET, { recursive: true });
  for (const [name, content] of expected) await writeFile(new URL(name, TARGET), content);
  console.log(`Gerados: ${[...expected.keys()].join(', ')}`);
}
