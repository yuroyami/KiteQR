# Contributing

KiteQR is a port of ZXing `core` to common Kotlin. The code in `kiteqr/src` uses the Kotlin standard library only,
with no `expect` or `actual`. Test code may use both.

## Building

KiteQR builds with the Kotlin Toolchain (`./kotlin`), which downloads its own JDK. Android steps need the Android SDK in
`ANDROID_HOME`.

```bash
./kotlin build
```

`./kotlin run -m sample` opens the desktop sample.

The toolchain builds klibs only, so a script links the `KiteQR` and `KiteQRCompose` Apple frameworks:

```bash
python3 .github/scripts/apple_frameworks.py --build-type release
```

## Running the tests

```bash
./kotlin test -p jvm
```

```bash
./kotlin test -p linuxX64 -v release -m kiteqr
```

```bash
python3 .github/scripts/web-tests/run.py
```

The last command needs Node 24.4 or newer. Use the release variant for the native targets: the debug binaries take
several times as long to read the images. The workflow `.github/workflows/test.yml` runs every tier below.

| Tier | Targets | Images |
|---|---|---|
| Full | `jvm`, `linuxX64`, `macosArm64`, `mingwX64` | all, checked against the thresholds of ZXing |
| Subset | `js` and `wasmJs` in Node, the Apple simulators | 80, each of which must be read |
| Logic only | `wasmWasi`, browsers | none, because these targets cannot read files |
| Compile only | devices, other processors, Android Native | no test runs |

## The test images

The images are not in this repository. The local plugin `build-plugins/zxing-corpus` fetches them with Git the first
time a test is built, and puts them into `build/zxing-corpus`. The revision of ZXing is pinned in `kiteqr/module.yaml`,
next to the number of files it has. The build fails when that number is wrong.

The subset is the first image of each suite in name order, plus the middle one of each suite with more than 20 images.
Some of those images cannot be read in every rotation, with ZXing or with KiteQR, so `subsetReplacements` in
`kiteqr/module.yaml` names the next one that can. The full tier checks the subset images too, so a bad choice fails
on the JVM first. The two blurry suites `ean13-5` and `upca-6` have thresholds of zero, and nothing reads their images.

## Tests ported from ZXing

The tests of ZXing `core` are ported under the package they have upstream. A class that is called `XxxTestCase` there
is called `XxxTest` here, because the JVM test runner of the Kotlin Toolchain runs only classes named `Test*`, `*Test`
or `*Tests`. It leaves out any other class without a message.

Keep the assertions and thresholds of upstream. Where one has to change, mark it with a `Deviation:` comment and add
it here:

| Test | Change | Reason |
|---|---|---|
| `RSS14BlackBox2Test` | 2 misreads allowed with try harder, not 1 | `1.png` holds a DataBar Expanded Stacked symbol, which KiteQR reads. The expected text is of another symbol. |
| `Code128WriterTest.testRoundtrip` | Expects the separator between two fields | KiteQR returns it ([issue 101](https://github.com/yuroyami/KiteQR/issues/101)). |
| `EncoderTest` (QR), GS1 tests | `%` is a byte segment, and the decoded text is compared, not the modules | Upstream writes a `%` that reads back as a separator ([issue 77](https://github.com/yuroyami/KiteQR/issues/77)). |
| `StringUtilsTest.testRandom` | Expects ISO-8859-1 | Upstream falls back to the default charset of the JVM. Common Kotlin has none. |
| `ParsedReaderResultTest` | Fixed date format | KiteQR does not format dates by locale. |
| `QRCodeWriterTest.renderResultThrowsExIfCcodeIsNull` | Left out | A `null` code does not compile in Kotlin. |

The image tests turn pixels into luminance with the weights of upstream's `BufferedImageLuminanceSource`, because the
thresholds were set with those. `RGBLuminanceSource` weighs the colours differently and reads slightly fewer images.

## Releasing

The workflow `.github/workflows/publish.yml` builds both libraries, signs them and sends them to Maven Central.

1. Set the same new version in `kiteqr/module.yaml` and `kiteqr-compose/module.yaml`, and in the install instructions.
2. Add the version to `CHANGELOG.md`.
3. Wait until the workflow `Tests` passes on `main`.
4. Run the workflow `Publish` by hand with `dry_run` on. It builds, signs and checks everything, and uploads nothing.
5. Publish a GitHub release with the tag `v<version>`. This starts the upload.

Warning: Maven Central publishes the release as soon as its checks pass. A published version cannot be changed or removed.
