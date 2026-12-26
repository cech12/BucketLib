# Testing

BucketLib is tested with GameTests on Fabric and NeoForge (NeoForge twice: without and with the NeoForge milk fluid).
They run in CI in the build job (`gametest: true`). The rendering of the buckets is tested with client game tests in a
real game client (CI job "Client Game Test"). Publishing needs build, all game tests and the server start test.

```bash
./gradlew runGameTestServer            # all loaders (NeoForge also runs runGameTestServerMilk)
./gradlew :fabric:runGameTestServer
./gradlew :neoforge:runGameTestServer
./gradlew runClientGameTest            # client game tests, all loaders (also :fabric: or :neoforge:)
```

The client game tests open a game window for each loader, which closes itself afterward. Do not click or type in it.
Without a display use `xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClientGameTest` (needs the package
`mesa-vulkan-drivers`). Report: `<loader>/build/clientgametest-report.xml`, all screenshots of the tests:
`<loader>/build/clientgametest-screenshots/`.

Reports: `<loader>/build/gametest-report.xml` (`gametest-milk-report.xml`), code coverage (JaCoCo, BucketLib classes
without client code and mixin classes): `<loader>/build/reports/jacoco/gametest/html/index.html`.

## Structure

```
common/src/gametest/java/.../gametest/   test logic (vanilla + BucketLib API only), shared by all loaders
  BucketLibGameTests                     central list of all test classes
  TestBuckets                            buckets of the test mod "bucketlibtest" (one per property combination)
  TestFluids, TestBlocks                 fluids and blocks of "other mods" for the cases vanilla does not have
  KnownIssues                            marks known bugs ("deactivated" tests, see below)
  ExpectedLogs                           hides log errors that tests provoke on purpose (and counts them)
  IGameTestPlatform                      loader specific operations (config, fluid API, ingredient sync, enchanting)
  tests/*Tests                           the tests, grouped by feature
  client/BucketRenderingTests            the client game tests
  client/ClientGameTestRunner            runs the client tests, writes the report and closes the game
  client/ClientTestContext               creates the test world, renders items and takes screenshots
  client/ItemScreen, RenderedItem        shows enlarged items, reads their pixels
common/src/gametest/resources/           test instances, environments, test mod assets/data
<loader>/src/gametest/                   thin adapter: test mod registration + IGameTestPlatform, loader specific recipes
```

The old `src/test` test mods were moved into the gametest source sets; the client runs load the test mod, so the
test buckets are still available for manual tests. `meta/milk_fluid_matches_the_run` needs the system property
`bucketlibtest.milkEnabled` of the NeoForge game test runs, so it fails when started by hand in the NeoForge client.
The test fluid with a throwing `getBucket()` (simulates a broken mod) is only registered in the game test runs
(system property `bucketlibtest.gameTestRun`); in the client runs it would fill the log, so its tests fail there when
started by hand.

### Writing a new test

1. Add a method to the matching class in `tests/` and register it: `tests.add("group/my_test", Class::myTest);`.
2. Add `common/src/gametest/resources/data/bucketlib/test_instance/group/my_test.json` (copy an existing one;
   `infinity/enabled/*` uses the environment `bucketlib:infinity_enabled`). `meta/every_test_function_has_an_instance`
   fails if it is missing or orphaned.
3. A found bug is not fixed in a test change: wrap only its assertion in
   `KnownIssues.run(helper, "KI-<n> ...", <platforms>, () -> ...)` and list it below. The test passes while the bug
   exists and fails as soon as it is fixed, then remove the marker.

Client game tests are added to `BucketRenderingTests.tests()`. Their known issues are listed in
`BucketRenderingTests.knownIssues()` and work the same way: the test passes while the bug exists.

## Known issues (marked with `KnownIssues`)

| Id | Issue | Loader | Description | Test |
|---|---|---|---|---|
| KI-25 | #131 | all | The model of buckets with a fluid is baked again for each frame, and the cache grows | `model/unchanged_fluid_buckets_keep_their_model` (client) |

All known issues are confirmed by the game test runs of all loaders (a marker fails as soon as its bug is fixed).
Every known issue has a GitHub issue (column "Issue").

## Features and tests

All test names are relative to `bucketlib:`. Every test runs on Fabric and NeoForge (NeoForge also with milk fluid).

| Area | Tests | What is checked |
|---|---|---|
| Registration | `registration/*` | data components, recipe serializers, ingredient types, fluid storage/capability of every bucket, error handling of `BucketLibApi`, tags, vanilla bucket blocks/entities, creative tabs, registry and fluid helpers |
| Properties | `properties/*` | allowed/denied fluids, entities, blocks (lists and tags), temperatures, milking, config suppliers, stack size, invalid values, getters |
| Contents | `content/*` | adding/removing fluid, milk, entity, block, storage format (compatibility), unknown/invalid ids, item names, item stack templates |
| World interaction | `fluid/*`, `cauldron/*`, `block/*` | picking up and placing fluids (waterlogging, replaceable blocks, nether), cauldrons, powder snow, creative mode, cracking |
| Entities and milk | `entity/*`, `milk/*` | fish, axolotl, tadpole, sulfur cube, entity data, axolotl/nautilus feeding and taming, milking, drinking |
| Dispenser | `dispenser/*` | picking up/placing fluids, powder snow and entities, stacked buckets, full dispenser, unusable buckets are dropped (also with an entity or powder snow) |
| Durability, Infinity, temperature | `durability/*`, `infinity/*`, `temperature/*` | damage per use, breaking, config changes, Unbreaking, Infinity config and effects, burning/freezing holders |
| Furnace | `furnace/*` | burn times, remainders, wet sponge, hoppers, fuel slot |
| Fluid API | `fluid_api/*` | other mods reading, filling and draining buckets through the loader API |
| Recipes | `ingredient/*`, `recipe/*`, `codec/*` | all ingredient types (tags with several entries, public API constructors), crafting remainders, cake recipe, bucket filling recipes, dyeing, repairing, json and network codecs |
| Fluids of other mods | `modded_fluid/*` | test fluids: own bucket and attributes (temperature, light, gas, name), no bucket, bucket of another fluid, milk bucket, throwing `getBucket()`, incompatible fluid source block, fluid without block is not placed, fluid of the water tag evaporates in the nether |
| Resources, setup | `resources/*`, `meta/*` | translations, textures, test buckets, every test function has an instance, KnownIssues marker, milk fluid of the NeoForge runs |

### Client game tests

Only Fabric offers an API for client game tests, so a small runner executes the same tests on every loader. In the gui
the rendered pixels are compared with the pixels of the textures. In the world only the color of the content is checked.

| What is checked | Tests |
|---|---|
| Every test bucket has a model and a particle texture for every display context | `model/every_bucket_has_a_model` |
| The baked models are reused | `model/unchanged_buckets_keep_their_model`, `model/unchanged_fluid_buckets_keep_their_model` |
| Empty bucket, water, lava: the fluid is drawn exactly in the area of the fluid mask | `gui/empty`, `gui/water_and_lava` |
| Fluid that is lighter than air: the bucket is upside down | `gui/lighter_than_air_fluid_is_upside_down` |
| Milk, powder snow, entities (lower base texture), content without texture | `gui/milk_powder_snow_and_entities`, `gui/content_without_texture` |
| Cracked texture: temperatures, cracking fluids, config change, Infinity | `gui/cracked*`, `gui/not_cracked_with_infinity` |
| Dyed bucket: default color, dye, the content is not dyed | `gui/dyed` |
| Everything looks the same after a resource reload (F3+T) | `gui/same_after_resource_reload` |
| Bucket in the hand and dropped item | `world/in_hand`, `world/dropped` |
| Luminous fluids glow in the dark (NeoForge only, on Fabric they look like vanilla buckets) | `world/luminous_fluid_glows_in_the_dark` |

## Bucket filling and transfer regressions

- `codec/required_filling_fields` covers missing `fluid`, `block` and `entity` in both recipe forms, in JSON and on
  the wire. `codec/optional_filling_fields` round-trips milk, powder snow and a sulfur cube without fluid.
  The two existing round-trip tests cover water. The network order remains type, fluid, block, entity.
- `recipe/two_bucket_slots` uses two occupied slots. Grid order breaks ties between compatible empty BucketLib
  buckets. The result uses one item from the target slot. Each other empty BucketLib bucket returns one item
  as a remainder. With no target the recipe cannot match or assemble. In contrast,
  `recipe/bucket_filling_with_several_buckets` tests alternatives for a single ingredient in the preview.
- `recipe/bucket_filling_of_data_packs` crafts and displays filling recipes of data pack files. They are loaded before item
  components and tags are available, which recipes decoded by a test do not cover. `recipe/bucket_filling_without_usable_bucket`:
  a recipe whose bucket cannot hold the content is loaded, but matches nothing and is not displayed.
- `ingredient/empty_buckets_of_other_mods`: an item or tag accepts and shows empty buckets of other mods, but no filled buckets.
- `ingredient/vanilla_empty_candidates` compares candidate lists and stack matching for an explicit vanilla bucket,
  a mixed tag and a missing item. See also `ingredient/empty`, `empty_item`, `empty_tag` and `unknown_ids_match_nothing`.
  `recipe/crafter_vanilla_bucket` powers a crafter containing a vanilla bucket and an amethyst shard and verifies the output.
- `entity/anvil_names` compares survival pickup and release with vanilla. The fish supplies the custom name
  at capture, including an absent name. Release leaves an unnamed bucket (#103). Restoring an earlier anvil
  name would require a separate design decision and storage.
- `fluid_api/milk_transactions` checks committed insertion, extraction, water refill, rollback of both operations
  and denied milking. With milk disabled it checks that water cannot replace milk.
- `infinity/enabled/blocked_salmon` checks the single dropped stack including all components.
  `dispenser/last_use` complements the player and fluid API durability tests. All three consume the last
  durability point. A dispenser and a survival player place water, while the fluid API transfers 1000 mB.

## Code coverage

Every game test run is measured with JaCoCo (only BucketLib classes):

| Report | Content |
|---|---|
| `<loader>/build/reports/jacoco/gametest/html/index.html` | common + loader specific classes of one loader |
| `build/reports/jacoco/gametest/html/index.html` (`./gradlew jacocoMergedGameTestReport`) | common classes, merged over all loaders |

The client game tests have their own report with the client classes only:
`<loader>/build/reports/jacoco/clientgametest/html/index.html`.

The old test suites of Ceramic Bucket (`CeramicBucket/forge/src/test`) and the former Forge tests of BucketLib
(`forge/src/test`) were compared with these tests; all applicable cases are part of the feature tests above (cases for
removed Minecraft mechanics are obsolete).

Excluded from the server reports: client only code (models, tints, JEI, REI, ModMenu) and mixin classes (their code is merged into Minecraft
classes, the tests check their behavior). On NeoForge `UniversalBucketItem` is changed by a mixin, so it is excluded from the NeoForge report and only
measured by the Fabric run (the mixin adds the NeoForge methods `supportsEnchantment`/`isPrimaryItemFor`; the Mixin
session id differs per run, so even the dumped classes of two runs do not match). Declaring both methods directly in
`UniversalBucketItem` (like `getMaxStackSize(ItemStack)`) would make the mixin unnecessary and the class measurable on
NeoForge; this is a mod change for a later PR. The remaining gaps are mostly the code paths of the known issues (they are covered as soon
as the bugs are fixed), code that only runs on clients (`CommonLoader.createLootContext`, `RegistryUtil.getRegistryAccess`,
`IFluidHelper.getFluidTintColor`) or in production, and defensive code for fluids of other mods (e.g. fluids whose
`getBucket()` throws) that would need test fluids.

## CI

`.github/workflows/cicd-workflow.yml` runs build and game tests in one job (`gametest: true` of the shared build
workflow of cech12/MinecraftModActions), then the client game tests (virtual display, Vulkan software rendering;
screenshots in the artifact "client-gametest") and the server start test of the release jars (Fabric, NeoForge).
Publishing on a tag needs all of them. `server-starttest-newest.yml` runs the server start test weekly with the newest versions.

## Log output

The game test logs only contain real problems and the "Known issue still present" warnings of the `KnownIssues`
markers. `ExpectedLogs` hides the errors that BucketLib logs for the test fluid whose `getBucket()` throws (it would
log a stack trace for every bucket when the creative tabs are built). REI is not loaded on the Fabric game test server
(it logs an error for every brewing recipe there); it stays in the client run. The generated IDE run configuration
"Fabric GameTest Server" uses the module classpath and still loads REI, so these errors can appear there.

## Not tested automatically

JEI, REI and the ModMenu config screen are not tested, check them manually in the client runs (test buckets of
`bucketlibtest`). The client game tests also do not cover the textures and tints of real fluids of other mods, the
NeoForge milk fluid, item frames, the third person view, the enchantment glint and hardware accelerated rendering.
Note: dyeing needs a `minecraft:crafting_dye` recipe per bucket (the tag `#minecraft:dyeable` is
not enough), see `data/bucketlibtest/recipe/colored_bucket_dyed.json`.
