package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLaunchContractTest {
    @Test
    fun `initial destination is gallery`() {
        assertEquals(AppDestination.GALLERY, AppLaunchContract.initialDestination)
    }
}
