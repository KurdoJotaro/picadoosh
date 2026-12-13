package io.github.kurdojotaro.picadoosh.core.contracts

enum class SyntheticFixtureKey {
    IMAGE,
    VIDEO,
}

data class SyntheticMoveFixture(
    val key: SyntheticFixtureKey,
    val assetFileName: String,
    val displayName: String,
    val mediaKind: MediaKind,
    val mimeType: String,
    val sourceRelativePath: String,
    val sizeBytes: Long,
    val sha256: String,
) {
    init {
        require(assetFileName.isNotBlank())
        require(MoveRelativePathPolicy.isValidDisplayName(displayName))
        require(MoveRelativePathPolicy.isNormalized(sourceRelativePath))
        require(sizeBytes > 0)
        require(sha256.matches(Regex("[0-9a-fA-F]{64}")))
        require(
            when (mediaKind) {
                MediaKind.IMAGE -> mimeType.startsWith("image/", ignoreCase = true)
                MediaKind.VIDEO -> mimeType.startsWith("video/", ignoreCase = true)
            },
        )
    }
}

data class SyntheticFixtureCandidate(
    val fixture: SyntheticMoveFixture,
    val source: MoveSourceIdentity,
    val revision: MoveSourceRevision,
    val volume: MediaStoreVolumeSnapshot,
    val ownerPackageName: String,
) {
    init {
        require(source.volumeName == volume.volumeName)
        require(ownerPackageName == M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID)
        require(revision.displayName == fixture.displayName)
        require(revision.relativePath in M0SyntheticMovePolicy.allowedRelativePaths(fixture))
        require(revision.sizeBytes == fixture.sizeBytes)
    }

    fun approvalFor(
        operationId: MoveOperationId,
        targetOptionId: MoveTargetOptionId,
        undoOf: MoveOperationId? = null,
    ): MoveApprovalEvidence {
        val policy = if (undoOf == null) {
            M0SyntheticMovePolicy.forwardPolicy(fixture, source.volumeName)
        } else {
            M0SyntheticMovePolicy.undoPolicy(fixture, source.volumeName)
        }
        val target = requireNotNull(policy.options.singleOrNull { it.optionId == targetOptionId }) {
            "Target option is not approved for this fixture operation"
        }
        return MoveApprovalEvidence(
            request = SafeMoveRequest(
                operation = MoveOperationLink(operationId, undoOf),
                source = source,
                approvedRevision = revision,
                target = target.target,
            ),
            approvedTargetOptionId = targetOptionId,
            mediaKind = fixture.mediaKind,
            mimeType = fixture.mimeType,
            approvedVolume = volume,
            syntheticContentSha256 = fixture.sha256,
            syntheticFingerprintVerified = true,
            expectedOwnerPackageName = ownerPackageName,
        ).also {
            require(M0SyntheticMovePolicy.isAllowed(it))
        }
    }
}

/**
 * M0-only allowlist. It contains no URI and cannot select arbitrary device media.
 * ST-01 A/B remain equal test candidates; neither is a default.
 */
object M0SyntheticMovePolicy {
    const val PICADOOSH_APPLICATION_ID = "io.github.kurdojotaro.picadoosh"
    const val ST01_APPLICATION_ID = "io.github.kurdojotaro.picadoosh.st01"
    const val FIXTURE_OWNER_APPLICATION_ID = "io.github.kurdojotaro.picadoosh.fixtureowner"
    const val EXTERNAL_PRIMARY_VOLUME = "external_primary"

    val image = SyntheticMoveFixture(
        key = SyntheticFixtureKey.IMAGE,
        assetFileName = "picadoosh_fixture_image.jpg",
        displayName = "PICADOOSH_M0_02D1_FIXTURE_IMAGE.jpg",
        mediaKind = MediaKind.IMAGE,
        mimeType = "image/jpeg",
        sourceRelativePath = "Pictures/PicadooshM0FixtureSource/",
        sizeBytes = 230,
        sha256 = "0893A95C6D8FF3ABCAB02C54E6334D556112C79EECCA27A38086E32CA8D3F837",
    )

    val video = SyntheticMoveFixture(
        key = SyntheticFixtureKey.VIDEO,
        assetFileName = "picadoosh_fixture_video.mp4",
        displayName = "PICADOOSH_M0_02D1_FIXTURE_VIDEO.mp4",
        mediaKind = MediaKind.VIDEO,
        mimeType = "video/mp4",
        sourceRelativePath = "Movies/PicadooshM0FixtureSource/",
        sizeBytes = 948,
        sha256 = "7A6F4A6BE9151EB772ACFD21852FF39E582A2362FAB60D3A85D75FC30F532DF9",
    )

    val all = listOf(image, video)

    fun allowedRelativePaths(fixture: SyntheticMoveFixture): Set<String> = buildSet {
        add(fixture.sourceRelativePath)
        addAll(
            forwardPolicy(fixture, EXTERNAL_PRIMARY_VOLUME).options.map {
                it.target.relativePath
            },
        )
    }

    fun fixture(key: SyntheticFixtureKey): SyntheticMoveFixture = when (key) {
        SyntheticFixtureKey.IMAGE -> image
        SyntheticFixtureKey.VIDEO -> video
    }

    fun forwardPolicy(
        fixture: SyntheticMoveFixture,
        volumeName: String,
    ): ApprovedMoveTargetPolicy = ApprovedMoveTargetPolicy(
        listOf(
            ApprovedMoveTarget(
                optionId = MoveTargetOptionId("ST-01-A"),
                mediaKind = fixture.mediaKind,
                target = MoveTarget(
                    volumeName = volumeName,
                    relativePath = "DCIM/Silinecekler/",
                    displayName = fixture.displayName,
                ),
            ),
            ApprovedMoveTarget(
                optionId = MoveTargetOptionId("ST-01-B"),
                mediaKind = fixture.mediaKind,
                target = MoveTarget(
                    volumeName = volumeName,
                    relativePath = when (fixture.mediaKind) {
                        MediaKind.IMAGE -> "Pictures/Silinecekler/"
                        MediaKind.VIDEO -> "Movies/Silinecekler/"
                    },
                    displayName = fixture.displayName,
                ),
            ),
        ),
    )

    fun undoPolicy(
        fixture: SyntheticMoveFixture,
        volumeName: String,
    ): ApprovedMoveTargetPolicy = ApprovedMoveTargetPolicy(
        listOf(
            ApprovedMoveTarget(
                optionId = MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
                mediaKind = fixture.mediaKind,
                target = MoveTarget(
                    volumeName = volumeName,
                    relativePath = fixture.sourceRelativePath,
                    displayName = fixture.displayName,
                ),
            ),
        ),
    )

    fun fixtureFor(approval: MoveApprovalEvidence): SyntheticMoveFixture? = all.singleOrNull {
        approval.mediaKind == it.mediaKind &&
            approval.mimeType == it.mimeType &&
            approval.request.approvedRevision.displayName == it.displayName &&
            approval.request.approvedRevision.sizeBytes == it.sizeBytes &&
            approval.syntheticContentSha256.equals(it.sha256, ignoreCase = true) &&
            approval.syntheticFingerprintVerified == true &&
            approval.expectedOwnerPackageName == FIXTURE_OWNER_APPLICATION_ID
    }

    fun policyFor(approval: MoveApprovalEvidence): ApprovedMoveTargetPolicy? {
        val fixture = fixtureFor(approval) ?: return null
        val request = approval.request
        if (request.source.volumeName != EXTERNAL_PRIMARY_VOLUME) return null

        val forwardPolicy = forwardPolicy(fixture, request.source.volumeName)
        val undoPolicy = undoPolicy(fixture, request.source.volumeName)
        return when {
            request.operation.undoOf == null &&
                request.approvedRevision.relativePath == fixture.sourceRelativePath &&
                forwardPolicy.contains(approval) -> forwardPolicy
            request.operation.undoOf != null &&
                forwardPolicy.options.any {
                    it.target.relativePath == request.approvedRevision.relativePath
                } && undoPolicy.contains(approval) -> undoPolicy
            else -> null
        }
    }

    fun isAllowed(approval: MoveApprovalEvidence): Boolean = policyFor(approval) != null
}
