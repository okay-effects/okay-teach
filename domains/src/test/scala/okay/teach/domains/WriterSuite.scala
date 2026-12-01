package okay.teach.domains

import java.nio.file.Files

/** a replies file read back into the writer's examples: each block beside the task that asked for it (T26) */
class WriterSuite extends munit.FunSuite:
  private val t = Teach.domains("tax-rules")
  private val rule = t.show(t.meanings.head)
  private val text = s"=== $rule\n--- en\nWhat is it?\nHow much?\n--- pl\nIle?\n"

  test("blocks: the meaning, the language, the reply"):
    assertEquals(Writer.blocks(text),
      Vector((rule, "en", "What is it?\nHow much?"), (rule, "pl", "Ile?")))

  test("examples: each block's task rebuilt with n from the file's name, in the passages × languages order"):
    val f = Files.createTempDirectory("w").resolve("cases.1-n4.jsonl.replies.txt")
    Files.writeString(f, text)
    val ex = Writer.examples(t, f)
    assertEquals(ex.map(_._2), Vector("What is it?\nHow much?", "Ile?"))
    assert(ex.head._1.contains("4") && ex.head._1.contains("English"), ex.head._1)
    assert(ex(1)._1.contains("Polish"), ex(1)._1)
