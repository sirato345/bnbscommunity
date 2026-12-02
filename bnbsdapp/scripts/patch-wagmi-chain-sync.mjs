import { readFile, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'

const connectorPath = resolve('node_modules/@wagmi/core/dist/esm/connectors/injected.js')
const packagePath = resolve('node_modules/@wagmi/core/package.json')
const { version } = JSON.parse(await readFile(packagePath, 'utf8'))

if (version !== '2.22.1') {
  throw new Error(
    `Expected @wagmi/core 2.22.1, found ${version}. Review the injected chain-sync patch before upgrading.`
  )
}

let source = await readFile(connectorPath, 'utf8')

// switchChain resolves as soon as a 'change' event for the target chain is seen, but the wallet
// can still report the previous chain via eth_chainId. wagmi then fails with
// "The current chain of the connector does not match the connection's chain".
// Wait until the wallet really reports the target chain; otherwise resync wagmi with the wallet
// and fail the switch instead of letting the transaction continue on the wrong chain.
const marker = '// wallet-chain-sync patch'
const original = /(\n(\s*)\]\);\n)(\s*)return chain;(\s*\}\s*catch \(err\) \{)/
const patch = (indent) =>
  [
    `${indent}${marker}`,
    `${indent}for (let i = 0; i < 40 && (await this.getChainId()) !== chainId; i++)`,
    `${indent}    await new Promise((r) => setTimeout(r, 250));`,
    `${indent}const actualChainId = await this.getChainId();`,
    `${indent}if (actualChainId !== chainId) {`,
    `${indent}    config.emitter.emit('change', { chainId: actualChainId });`,
    `${indent}    throw new SwitchChainError(new Error('Wallet did not switch to the requested chain.'));`,
    `${indent}}`,
  ].join('\n')

if (!source.includes(marker)) {
  if (!original.test(source)) {
    throw new Error('Could not locate switchChain in @wagmi/core 2.22.1 injected connector.')
  }
  source = source.replace(
    original,
    (_, head, _indent, indent, tail) => `${head}${patch(indent)}\n${indent}return chain;${tail}`
  )
  await writeFile(connectorPath, source)
}
