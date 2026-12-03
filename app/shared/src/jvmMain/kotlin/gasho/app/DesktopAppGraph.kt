package gasho.app

import gasho.core.client.FileRegistrationStore

/** デスクトップのアプリの部品。登録は `~/.gasho-mobile/registration.json` に置く。ネットワークは見張らない。 */
fun desktopAppGraph(): AppGraph = AppGraph(FileRegistrationStore())
