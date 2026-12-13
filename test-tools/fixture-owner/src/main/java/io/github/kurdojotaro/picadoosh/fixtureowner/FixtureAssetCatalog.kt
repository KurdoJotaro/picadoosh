package io.github.kurdojotaro.picadoosh.fixtureowner

import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy

object FixtureAssetCatalog {
    const val OWNER_APPLICATION_ID = M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID
    const val PICADOOSH_APPLICATION_ID = M0SyntheticMovePolicy.PICADOOSH_APPLICATION_ID
    const val ST01_APPLICATION_ID = M0SyntheticMovePolicy.ST01_APPLICATION_ID

    val allowedPeerApplicationIds = setOf(
        PICADOOSH_APPLICATION_ID,
        ST01_APPLICATION_ID,
    )

    val image = M0SyntheticMovePolicy.image
    val video = M0SyntheticMovePolicy.video
    val all = M0SyntheticMovePolicy.all
}
