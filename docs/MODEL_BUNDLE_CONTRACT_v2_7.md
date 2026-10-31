# MODEL / RUNTIME BUNDLE SÖZLEŞMESİ — v2.7 (tasarım, kod değil)

Amaç: Sağlayıcı ve model bağımsız AI mimarisi D-06'yı doğrulanabilir bir adapter ve manifest protokolüne çevirmek. Bu belge F/T/D kararlarını değiştirmez.

## Ayrımlar

`ModelCatalog` model paketlerini ve lisansları kaydeder, `ModelImporter` çevrimdışı USB içe alma/isteğe bağlı indirme için **aynı doğrulama** uygular, `ModelRuntimeAdapter` çıkarım oturumunu açıp kapar, `ImagePreprocessor` deterministik piksel dönüşümü yapar, `TextTokenizer` sözcüksel parçalama uygular, `EmbeddingIndexer` vektörleri yalnız kendi model-uzayında tutar, `SimilaritySearch` aramayı gerçekleştirir; `FaceDetector/FaceEmbedder/FaceClusterer` ayrı arayüzlerdir. Hiçbir AI modülü `MoveCoordinator`, delete, trash veya ContentResolver write portu kullanamaz.

## Model manifest zorunlu alanları

`model_id`; `bundle_revision`; `upstream_url`; `upstream_commit_sha`; `artifact_sha256`; `artifact_size`; `code_license`; `weights_license`; `tokenizer_license`; `redistribution_rights`; `model_format`; `expected_input_shape`; `input_color_space`; `normalization`; `tokenizer_vocabulary_hash`; `paired_image_or_text_encoder_id`; `embedding_dimension`; `output_normalization`; `min_android_api`; `native_abi`; `supported_runtime`; `required_ops`; `model_space_id`; `cpu_memory_budget_estimate`; `license_review_owner`; `license_review_date`. Her bağlı dosyanın kendi hash'i tutulur. Bilinmeyen format, eksik tokenization, belirsiz ağırlık lisansı, boyut aşımı => YÜKLEME ENGELİ.

## Ürün güvenliği

- Model paketleri asla çalıştırılabilir `.py`, `.sh`, `.bat` veya model kartı talimatı yürütmez.
- Denetim sonrası model yalnız okuma ile taşınır; yazma yalnız uygulamaya özel model kasasına.
- Yeni model orijinal medyanın byte/EXIF/veri içeriğini değiştiremez.
- Farklı `model_space_id` vektörleri karşılaştırılmaz; yeni indeks tamamlanana kadar eski indeks korunur.
- Kullanıcı etiketi, kişi adı ve pozitif/negatif örnekleri embedding silinmesiyle kaybolmaz.
- Tek aktif ağır model oturumu (başlangıç hedefi); artan bellek/termal/pil durumlarında `PAUSED_BY_DEVICE`.
- CI'da gerçek yüz/medya modeli yerine stublar/sentetik artefaktlar.

## İnsan onayı ve açık gate'ler

`MODEL-01`: image/text pair + tokenizer + lisans/revision + Android export; `MODEL-02`: gerçek cihaz TR benchmark; `FACE-01`: uygun license yüz embedder + kişi düzeltme testleri; `PERF-01`: RAM/heat/pil sınırları. Hiçbiri henüz KANITLANMIŞ değildir.
