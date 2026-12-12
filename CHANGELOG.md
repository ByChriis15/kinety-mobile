# Changelog

## [1.5.0](https://github.com/ByChriis15/kinety-mobile/compare/v1.4.1...v1.5.0) (2026-12-12)


### Features

* **notifications:** parse ticket app name and occurrence metadata ([e98942b](https://github.com/ByChriis15/kinety-mobile/commit/e98942bb14e6501bcf3e504fda0abbf28818b85f))


### Bug Fixes

* **notifications:** silence self-initiated agent alerts and format ticket notifications ([fd38505](https://github.com/ByChriis15/kinety-mobile/commit/fd3850535e3163c6697ffe5a894095b52ae8ae8b))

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
