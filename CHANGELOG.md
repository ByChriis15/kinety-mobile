# Changelog

## [1.3.0](https://github.com/ByChriis15/kinety-mobile/compare/v1.2.0...v1.3.0) (2026-12-11)


### Features

* **auth:** add username and password checklist to Clerk sign-up and wire remote sync ([ee7478b](https://github.com/ByChriis15/kinety-mobile/commit/ee7478b4b702b42b48a6d55e37e62bcdfd27bed5))
* **carion:** add full Carion AI tools, slash commands, vision, and safety protections ([a40191a](https://github.com/ByChriis15/kinety-mobile/commit/a40191a92eeec6fcdd8995406636be6cb9cc7607))
* **carion:** add native Markdown renderer and unit tests for AI responses ([c925232](https://github.com/ByChriis15/kinety-mobile/commit/c925232d9cbc024a5f2328e43409da97217b0698))
* complete Kinety Mobile implementation with SQLite, DataStore, Merlot UI, and Backend sync ([f889795](https://github.com/ByChriis15/kinety-mobile/commit/f889795875fe21525c01e180b9cec97019296f91))
* **data:** add remote clients, workspace models and SSOT repository abstraction ([5fadf3f](https://github.com/ByChriis15/kinety-mobile/commit/5fadf3f3d8589e6b1d74aaefd10b62b59946cc9c))
* **data:** add remote project/module CRUD endpoints and local module cache ([0e2abc1](https://github.com/ByChriis15/kinety-mobile/commit/0e2abc1a7089b39dd45c637887e2d731c40fd3ee))
* **data:** add rich issue models, offline outbox, SSE stream, and persistent session auth ([ea13bf1](https://github.com/ByChriis15/kinety-mobile/commit/ea13bf1ba16949387209610b846ac2bc7582bfef))
* **di:** add manual dependency injection with AppContainer and ViewModelProvider.Factory ([7afe4e2](https://github.com/ByChriis15/kinety-mobile/commit/7afe4e22ef68f7cb32d89a8a2e74364140c6f4fa))
* initialize Kinety Mobile Android native project (Compose + Material3) ([ad32105](https://github.com/ByChriis15/kinety-mobile/commit/ad32105ea1f7ac9d0023f99ff284ce5954a4ec31))
* **issues:** fix duplicate creation, enable self-assignment, and add full issue detail parity ([7484988](https://github.com/ByChriis15/kinety-mobile/commit/7484988e239f9e77ce64d447f09ed4ad4898737b))
* **remote-review:** add live WebRTC screen viewer, canvas annotator and batch promotion ([70bdae0](https://github.com/ByChriis15/kinety-mobile/commit/70bdae091471127c34620072d2c1f593252fbdc1))
* **sync,ui:** add Pull-to-Refresh, offline banner, and enhanced project detail views ([29fda04](https://github.com/ByChriis15/kinety-mobile/commit/29fda044c62ab50f696beb919182877d189e2bc6))
* **ui:** add MVVM ViewModels with StateFlow and SharedFlow across screens ([81d0875](https://github.com/ByChriis15/kinety-mobile/commit/81d08758844051a061e45368b5f1ef525c81b86c))
* **ui:** update theme palette, navigation routes and stateless components ([76d5f4c](https://github.com/ByChriis15/kinety-mobile/commit/76d5f4cb9f6428b6abbd593a20e0b65bc3fe517d))


### Bug Fixes

* **ci:** ensure gradlew has executable permission on Linux runners ([5296007](https://github.com/ByChriis15/kinety-mobile/commit/52960078d2bf7a87288e319a96aaae9838c9fc0e))
* **remote-review:** eliminate WebRTC lock deadlock/ANR using dedicated single-thread executor ([68e7e30](https://github.com/ByChriis15/kinety-mobile/commit/68e7e30e37296399eaca5bbc8c020741480dd603))
* **ui:** prevent KPI tile labels from clipping on compact screens ([3b3d10f](https://github.com/ByChriis15/kinety-mobile/commit/3b3d10f7a4bb5cc61c72e05506bfb044c8023479))


### Code Refactoring

* **ui:** wire screens to ViewModels with collectAsStateWithLifecycle and state hoisting ([f2f1b7d](https://github.com/ByChriis15/kinety-mobile/commit/f2f1b7d275bd870cb457931209ee6fa63de875a8))
