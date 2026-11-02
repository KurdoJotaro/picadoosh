package io.github.kurdojotaro.picadoosh.feature.ai

object EmbeddingGemma2ProductConfig {
    const val MODEL_FILE_NAME = "embeddinggemma-2-text-vision-440m.litertlm"
    const val MODEL_BYTE_SIZE = 387_710_976L
    const val MODEL_SHA256 = "92dcbea108899e5d6e30d919b0744f90d9967e80c67a4ab5503ac16d54f62eb0"
    const val EMBEDDING_DIMENSION = 256

    val artifactExpectation = ModelArtifactExpectation(
        fileName = MODEL_FILE_NAME,
        byteSize = MODEL_BYTE_SIZE,
        sha256 = MODEL_SHA256,
    )

    val manifest = ModelSpaceManifest(
        modelId = "litert-community/embeddinggemma-2-text-vision-440m-litert-lm",
        modelRevision = "e301f74d5551b0c2641bd5cb4652a76239d5c5f8",
        artifactSha256 = MODEL_SHA256,
        runtimeId = "com.google.ai.edge.litertlm:litertlm-android",
        runtimeVersion = "0.18.1",
        tokenizerRevision = "embedded-in-litert-container-e301f74d",
        preprocessingRevision = "eg2-image-v70-query-model-card-prefix-v1",
        embeddingDimension = EMBEDDING_DIMENSION,
        normalization = VectorNormalization.L2,
    )
}
