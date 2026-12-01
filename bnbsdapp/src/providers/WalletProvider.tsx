import { createConfig as createBigmiConfig, type Config as BigmiConfig } from '@bigmi/client'
import { bitcoin, createClient, http } from '@bigmi/core'
import { BigmiProvider } from '@bigmi/react'
import { ChainType } from '@lifi/sdk'
import {
  createDefaultWagmiConfig,
  useSyncWagmiConfig,
  WalletManagementProvider,
} from '@lifi/wallet-management'
import { createNetworkConfig, SuiClientProvider, WalletProvider as SuiWalletProvider } from '@mysten/dapp-kit'
import { getFullnodeUrl } from '@mysten/sui/client'
import { ConnectionProvider, WalletProvider as SolanaWalletProvider } from '@solana/wallet-adapter-react'
import { createTheme, ThemeProvider } from '@mui/material/styles'
import { type FC, type PropsWithChildren, useMemo } from 'react'
import { arbitrum, avalanche, base, blast, bsc, fantom, linea, mainnet, mantle, optimism, polygon, polygonZkEvm, zkSync } from 'viem/chains'
import { WagmiProvider } from 'wagmi'

// 去https://dashboard.reown.com/注册的ID
const projectId = import.meta.env.VITE_WALLET_CONNECT_PROJECT_ID

const muiTheme = createTheme({
  cssVariables: true,
  shape: { borderRadius: 12 },
})

const { networkConfig } = createNetworkConfig({
  mainnet: { url: getFullnodeUrl('mainnet') },
})

const wagmiChains = [
  mainnet, bsc, arbitrum, optimism, polygon, avalanche, base, linea, polygonZkEvm,
  zkSync, blast, mantle, fantom,
]

const WagmiWalletConfig: FC<PropsWithChildren> = ({ children }) => {
  const walletConnect = useMemo(
    () => (projectId ? { projectId } : undefined),
    [],
  )
  const wagmi = useMemo(
    () =>
      createDefaultWagmiConfig({
        ...(walletConnect ? { walletConnect } : {}),
        wagmiConfig: { ssr: true },
      }),
    [walletConnect],
  )
  const walletConfig = useMemo(
    () => ({
      enabledChainTypes: [ChainType.EVM],
      ...(walletConnect ? { walletConnect } : {}),
    }),
    [walletConnect],
  )

  useSyncWagmiConfig(wagmi.config, wagmi.connectors, wagmiChains)

  return (
    <WagmiProvider config={wagmi.config} reconnectOnMount={false}>
      <ThemeProvider theme={muiTheme}>
        <WalletManagementProvider config={walletConfig}>
          {children}
        </WalletManagementProvider>
      </ThemeProvider>
    </WagmiProvider>
  )
}

export const WalletProvider: FC<PropsWithChildren> = ({ children }) => {
  const bigmiConfig = useMemo(
    () =>
      createBigmiConfig({
        chains: [bitcoin],
        connectors: [],
        client({ chain }) {
          return createClient({ chain, transport: http() })
        },
        ssr: true,
      }) as BigmiConfig,
    [],
  )

  return (
    <SuiClientProvider networks={networkConfig} defaultNetwork="mainnet">
      <SuiWalletProvider autoConnect={false}>
        <BigmiProvider config={bigmiConfig} reconnectOnMount={false}>
          <ConnectionProvider endpoint="https://api.mainnet-beta.solana.com">
            <SolanaWalletProvider wallets={[]} autoConnect={false}>
              <WagmiWalletConfig>{children}</WagmiWalletConfig>
            </SolanaWalletProvider>
          </ConnectionProvider>
        </BigmiProvider>
      </SuiWalletProvider>
    </SuiClientProvider>
  )
}
