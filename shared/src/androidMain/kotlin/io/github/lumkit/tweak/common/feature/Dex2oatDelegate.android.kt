package io.github.lumkit.tweak.common.feature

import io.github.lumkit.tweak.service.Dex2oatService

actual fun commitStartDex2oat(mode: Dex2oatMode) {
    Dex2oatService.start(mode)
}
