# Changelog

## [1.6.0](https://github.com/ByChriis15/kinety-mobile/compare/v1.5.0...v1.6.0) (2026-12-30)


### Features

* **ios:** refine native UITabBar layout and positioning ([fa92a5f](https://github.com/ByChriis15/kinety-mobile/commit/fa92a5f0dc711ab52ccd8afc34628591b6c959c6))
* **ios:** refine native UITabBar layout and positioning ([20452c7](https://github.com/ByChriis15/kinety-mobile/commit/20452c7fb0cb22dba9c40016dfc76bd374cf5754))


### Bug Fixes

* **ios:** add camera and microphone usage descriptions for WebRTC ([cbfce32](https://github.com/ByChriis15/kinety-mobile/commit/cbfce32108602cbca88b3bd8303f7177861f9db5))
* **ios:** extract UIGestureRecognizerDelegate to avoid UIView override conflict ([2186239](https://github.com/ByChriis15/kinety-mobile/commit/21862397d22227a1b97f2c9e6212089089ef4231))
* **ios:** refine Liquid Glass bottom nav bar layout and haptics ([10f33ed](https://github.com/ByChriis15/kinety-mobile/commit/10f33ed8ec97ea92481e2c03c47c7e74c75391f2))
* **ios:** resolve iOS build errors and local env fallback ([3dc9da7](https://github.com/ByChriis15/kinety-mobile/commit/3dc9da713a242980b5403fdc8aab49a9170f93ce))

## [1.5.0](https://github.com/ByChriis15/kinety-mobile/compare/v1.4.1...v1.5.0) (2026-12-29)


### Features

* **design:** fonts, type scale, tokens, haptics and motion ([e363b5c](https://github.com/ByChriis15/kinety-mobile/commit/e363b5cfaf43f1667f158b4ffc819db18e90fba2))
* **feed:** enhance feed screen and view model ([b4481eb](https://github.com/ByChriis15/kinety-mobile/commit/b4481eb27f53e2ef607a6a91be5048b0b6238dda))
* **ios:** add the iOS app and Codemagic TestFlight workflow ([1539468](https://github.com/ByChriis15/kinety-mobile/commit/15394688d26e089f524729d7ef415e4e30b619f3))
* **ios:** add WebRTC remote review, native notifications, and WidgetKit home widget ([d65f1d6](https://github.com/ByChriis15/kinety-mobile/commit/d65f1d678cc994d605ea9a6aa79ffd0269d3bf96))
* **ios:** configure BGTaskScheduler background notification sync ([d36ea18](https://github.com/ByChriis15/kinety-mobile/commit/d36ea186a7843dd3773e6f6a628a6bc71691acfe))
* **ios:** show the last crash error on the next launch ([2ab1d67](https://github.com/ByChriis15/kinety-mobile/commit/2ab1d67c014e69a722957db3e5a082026c20688e))
* **nav:** update bottom navigation and Carion drawer ([0d6e99b](https://github.com/ByChriis15/kinety-mobile/commit/0d6e99b9d6be572a7a72eb028c2786a65427ec83))
* **notifications:** parse ticket app name and occurrence metadata ([e98942b](https://github.com/ByChriis15/kinety-mobile/commit/e98942bb14e6501bcf3e504fda0abbf28818b85f))
* **projects:** add ProjectIcon component and refine projects screen ([a7c9760](https://github.com/ByChriis15/kinety-mobile/commit/a7c9760ebe39fc0dfccc2e5e97bee016d8cf68fb))
* **screens:** premium polish across the app screens ([a00ddd2](https://github.com/ByChriis15/kinety-mobile/commit/a00ddd26da8fa14daa6854968c75a7bcb85b99ec))
* **settings:** update session data handling and settings screen ([73b0987](https://github.com/ByChriis15/kinety-mobile/commit/73b0987fa8ea63f98cb78447b9b9d1da9d48716f))
* **shared:** migrate the app to Kotlin Multiplatform ([cebb58c](https://github.com/ByChriis15/kinety-mobile/commit/cebb58c852051e953e048b7563b2dd5ec8a389e4))
* **shared:** unify main features, sync fixes, notifications, and R8 into KMP ([1aa5b96](https://github.com/ByChriis15/kinety-mobile/commit/1aa5b96e55ff3528dcc1cececfa941325f8df834))
* **system:** deep links, shortcuts, sharing and a home widget ([554d278](https://github.com/ByChriis15/kinety-mobile/commit/554d2788fb800cefcfe0c2b06d778be1f2ed09c3))
* **tickets:** refine tickets screen UI ([4130370](https://github.com/ByChriis15/kinety-mobile/commit/41303703ea7fec055dbd5215f54a21a8b766e1a5))
* **tickets:** support tickets from connected apps ([bc16a16](https://github.com/ByChriis15/kinety-mobile/commit/bc16a168377c9b42411d86b5cac0d25bd1c7b793))
* **ui:** add multiplatform ImageDecode helper ([379a3b0](https://github.com/ByChriis15/kinety-mobile/commit/379a3b0ba2c798d724517eda8fda53a09f768798))
* **ui:** shared states, interactions and screen transitions ([f09244c](https://github.com/ByChriis15/kinety-mobile/commit/f09244cde9c4d74bcd302b708b8ab49b25f7cc5c))
* unify Android & iOS KMP codebase with main features ([9791bb8](https://github.com/ByChriis15/kinety-mobile/commit/9791bb8a4e362b691081dd5b1c181aa60e835001))


### Bug Fixes

* **ios:** align FileKit with Compose 1.10.3 to stop text field crash ([a5babcf](https://github.com/ByChriis15/kinety-mobile/commit/a5babcf22fcb84ad70b3421154104bc4245bc2a7))
* **notifications:** silence self-initiated agent alerts and format ticket notifications ([fd38505](https://github.com/ByChriis15/kinety-mobile/commit/fd3850535e3163c6697ffe5a894095b52ae8ae8b))
* **sync:** deduplicate project fetches, guard workspace generation, and preserve pending local issues ([4aa3f28](https://github.com/ByChriis15/kinety-mobile/commit/4aa3f28e314df67ff237e7b05154776577e1116f))
* **sync:** handle pending local projects and guard issue creation ([adf239c](https://github.com/ByChriis15/kinety-mobile/commit/adf239c7f4ea397d767575b0714e15dacb3bac90))
* **ui:** let lists reach the bottom edge under the floating bar ([9d9c093](https://github.com/ByChriis15/kinety-mobile/commit/9d9c093634e0afbc1c307cb1cfb7b7f1f8b5b88c))


### Code Refactoring

* **nav:** simplify KinetyBottomNav and MobileSectionsModal ([2c40ca8](https://github.com/ByChriis15/kinety-mobile/commit/2c40ca8b33e8e934272bae6f6bf4bb8c706a9c05))

## [1.4.1](https://github.com/ByChriis15/kinety-mobile/compare/v1.4.0...v1.4.1) (2026-12-12)


### Bug Fixes

* **build:** keep RoomDatabase constructors under R8 full mode ([e2f9d01](https://github.com/ByChriis15/kinety-mobile/commit/e2f9d01fd2ee355da778616001822001f7ca46b8))

## [1.4.0](https://github.com/ByChriis15/kinety-mobile/compare/v1.3.0...v1.4.0) (2026-12-11)


### Features

* **data:** add workspace invitations, goals CRUD, and native notification engine ([d080634](https://github.com/ByChriis15/kinety-mobile/commit/d080634853ad5a206cfa4ffe54938c86aacfcab1))
* **goals:** add Goals tab, progress cards, CRUD dialog, and issue goal filter ([eda836e](https://github.com/ByChriis15/kinety-mobile/commit/eda836e9e721fff64ac582793cfee10179ee1dd8))
* **mentions:** add [@mention](https://github.com/mention) autocomplete and highlighting in issues and comments ([2aa7226](https://github.com/ByChriis15/kinety-mobile/commit/2aa722672038e4cae1baf3b006df710d58ff9b8a))
* **notifications:** add device notification toggle and test alert in Settings ([04b0d4a](https://github.com/ByChriis15/kinety-mobile/commit/04b0d4afa8667bc368750a9bfed21a5a3c5a05f9))
* **workspaces:** add workspace creation, invitation banner, and notification deep links ([fff3595](https://github.com/ByChriis15/kinety-mobile/commit/fff359514163b4f84f3e714415b4fae26a70094b))


### Bug Fixes

* **build:** enable R8 optimization and obfuscation for release builds ([f47743b](https://github.com/ByChriis15/kinety-mobile/commit/f47743be1eba2b32fb073910259d3ddeefd2c670))

## [1.3.0](https://github.com/ByChriis15/kinety-mobile/compare/v1.2.0...v1.3.0) (2026-12-11)

### Features

* **remote-review:** add live WebRTC screen viewer, canvas annotator and batch promotion ([70bdae0](https://github.com/ByChriis15/kinety-mobile/commit/70bdae091471127c34620072d2c1f593252fbdc1))

### Bug Fixes

* **remote-review:** eliminate WebRTC lock deadlock/ANR using dedicated single-thread executor ([68e7e30](https://github.com/ByChriis15/kinety-mobile/commit/68e7e30e37296399eaca5bbc8c020741480dd603))
