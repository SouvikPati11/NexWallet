package com.example.ui.navigation

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val WALLET_SETUP = "wallet_setup"
    const val CREATE_WALLET = "create_wallet"
    const val IMPORT_WALLET = "import_wallet"

    const val HOME = "home"
    const val MARKET = "market"
    const val PORTFOLIO = "portfolio"
    const val SETTINGS = "settings"

    const val SEND = "send"
    const val RECEIVE = "receive"
    const val RECEIVE_HISTORY = "receive_history"
    const val COIN_DETAIL = "coin_detail/{assetId}"

    fun coinDetail(assetId: String): String = "coin_detail/$assetId"
}
