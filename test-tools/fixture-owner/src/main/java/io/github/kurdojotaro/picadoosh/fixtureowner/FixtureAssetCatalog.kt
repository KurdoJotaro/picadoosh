package io.github.kurdojotaro.picadoosh.fixtureowner

enum class FixtureMediaKind {
    IMAGE,
    VIDEO,
}

data class SyntheticFixtureAsset(
    val assetFileName: String,
    val displayName: String,
    val mimeType: String,
    val sourceRelativePath: String,
    val sha256: String,
    val sizeBytes: Long,
    val mediaKind: FixtureMediaKind,
)

object FixtureAssetCatalog {
    const val OWNER_APPLICATION_ID = "io.github.kurdojotaro.picadoosh.fixtureowner"
    const val PICADOOSH_APPLICATION_ID = "io.github.kurdojotaro.picadoosh"

    val image = SyntheticFixtureAsset(
        assetFileName = "picadoosh_fixture_image.jpg",
        displayName = "PICADOOSH_M0_02D1_FIXTURE_IMAGE.jpg",
        mimeType = "image/jpeg",
        sourceRelativePath = "Pictures/PicadooshM0FixtureSource/",
        sha256 = "0893A95C6D8FF3ABCAB02C54E6334D556112C79EECCA27A38086E32CA8D3F837",
        sizeBytes = 230,
        mediaKind = FixtureMediaKind.IMAGE,
    )

    val video = SyntheticFixtureAsset(
        assetFileName = "picadoosh_fixture_video.mp4",
        displayName = "PICADOOSH_M0_02D1_FIXTURE_VIDEO.mp4",
        mimeType = "video/mp4",
        sourceRelativePath = "Movies/PicadooshM0FixtureSource/",
        sha256 = "7A6F4A6BE9151EB772ACFD21852FF39E582A2362FAB60D3A85D75FC30F532DF9",
        sizeBytes = 948,
        mediaKind = FixtureMediaKind.VIDEO,
    )

    val all = listOf(image, video)
}
