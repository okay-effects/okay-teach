package okay.teach.mlx

import java.nio.file.Files

/** the adapter a reading loads is the page's file, whatever of the run's names it is given (T24) */
class ReaderFileSuite extends munit.FunSuite:
  test("a directory, training's file and the page's file all load the page's file"):
    val dir = Files.createTempDirectory("adapter")
    val page = Files.writeString(dir.resolve("reader.adapter.safetensors"), "")
    Files.writeString(dir.resolve("adapter.safetensors"), "")
    assertEquals(OnGpu.readerFile(dir), page)
    assertEquals(OnGpu.readerFile(dir.resolve("adapter.safetensors")), page)
    assertEquals(OnGpu.readerFile(page), page)

  test("training's file with no page's file beside it is an error, not an untaught reader"):
    val dir = Files.createTempDirectory("adapter")
    Files.writeString(dir.resolve("adapter.safetensors"), "")
    intercept[RuntimeException](OnGpu.readerFile(dir.resolve("adapter.safetensors")))
