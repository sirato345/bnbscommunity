import { useSyncWagmiConfig } from '@lifi/wallet-management'
import { useAvailableChains } from '@lifi/widget'
import { injected, walletConnect } from '@wagmi/connectors'
import { type FC, type PropsWithChildren, useMemo } from 'react'
import { createClient, http } from 'viem'
import { mainnet } from 'viem/chains'
import { createConfig, WagmiProvider } from 'wagmi'

// 去https://dashboard.reown.com/注册的ID
const projectId = import.meta.env.VITE_WALLET_CONNECT_PROJECT_ID

const connectors = [injected(), walletConnect({ projectId })]

export const WalletProvider: FC<PropsWithChildren> = ({ children }) => {
    const { chains } = useAvailableChains()

    // 同一个 config 实例必须同时给 sync 和 WagmiProvider，否则链状态不一致
    const config = useMemo(
        () =>
            createConfig({
                chains: [mainnet],
                client({ chain }) {
                    return createClient({ chain, transport: http() })
                },
                ssr: true,
            }),
        []
    )

    useSyncWagmiConfig(config, connectors, chains)

    return (
        <WagmiProvider config={config} reconnectOnMount={false}>
            {children}
        </WagmiProvider>
    )
}