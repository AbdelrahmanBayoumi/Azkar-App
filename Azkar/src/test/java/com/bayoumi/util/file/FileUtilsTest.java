package com.bayoumi.util.file;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;

public class FileUtilsTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void replaceFiles_replacesAllTargetsFromStaging() throws Exception {
        Path stagingDir = tempFolder.newFolder("staging").toPath();
        Path targetDir = tempFolder.newFolder("target").toPath();
        Path unrelated = targetDir.resolve("keep.txt");
        write(stagingDir.resolve("ar.json"), "new-ar");
        write(stagingDir.resolve("en.json"), "new-en");
        write(targetDir.resolve("ar.json"), "old-ar");
        write(targetDir.resolve("en.json"), "old-en");
        write(unrelated, "keep");

        FileUtils.replaceFiles(stagingDir, Arrays.asList(
                targetDir.resolve("ar.json"), targetDir.resolve("en.json")));

        Assert.assertEquals("new-ar", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("new-en", read(targetDir.resolve("en.json")));
        Assert.assertEquals("unrelated files must stay untouched", "keep", read(unrelated));
        Assert.assertFalse("staged files must be moved", Files.exists(stagingDir.resolve("ar.json")));
        Assert.assertFalse("staged files must be moved", Files.exists(stagingDir.resolve("en.json")));
    }

    @Test
    public void replaceFiles_restoresFirstFileWhenSecondMoveFails() throws Exception {
        Path stagingDir = tempFolder.newFolder("staging").toPath();
        Path targetDir = tempFolder.newFolder("target").toPath();
        write(stagingDir.resolve("ar.json"), "new-ar");
        write(stagingDir.resolve("en.json"), "new-en");
        write(targetDir.resolve("ar.json"), "old-ar");
        Files.createDirectory(targetDir.resolve("en.json"));
        write(targetDir.resolve("en.json").resolve("keep"), "blocking directory");

        try {
            FileUtils.replaceFiles(stagingDir, Arrays.asList(
                    targetDir.resolve("ar.json"), targetDir.resolve("en.json")));
            Assert.fail("A failure after the first move must abort and roll back the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("the already-replaced file must be restored", "old-ar", read(targetDir.resolve("ar.json")));
        Assert.assertTrue("the blocking path must be left untouched", Files.isDirectory(targetDir.resolve("en.json")));
        Assert.assertEquals("blocking directory", read(targetDir.resolve("en.json").resolve("keep")));
    }

    @Test
    public void replaceFiles_removesNewTargetsWhenLaterMoveFails() throws Exception {
        Path stagingDir = tempFolder.newFolder("staging").toPath();
        Path targetDir = tempFolder.newFolder("target").toPath();
        write(stagingDir.resolve("ar.json"), "new-ar");
        write(stagingDir.resolve("en.json"), "new-en");
        Files.createDirectory(targetDir.resolve("en.json"));
        write(targetDir.resolve("en.json").resolve("keep"), "blocking directory");

        try {
            FileUtils.replaceFiles(stagingDir, Arrays.asList(
                    targetDir.resolve("ar.json"), targetDir.resolve("en.json")));
            Assert.fail("A failure after a new file was created must abort and roll back the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertFalse("a target that did not exist before must be removed", Files.exists(targetDir.resolve("ar.json")));
        Assert.assertTrue("the blocking path must be left untouched", Files.isDirectory(targetDir.resolve("en.json")));
    }

    @Test
    public void replaceFiles_doesNotRewriteTargetsWhoseMoveWasNotReached() throws Exception {
        Path stagingDir = tempFolder.newFolder("staging").toPath();
        Path targetDir = tempFolder.newFolder("target").toPath();
        Path untouched = targetDir.resolve("ar.json");
        write(stagingDir.resolve("ar.json"), "new-ar");
        write(stagingDir.resolve("en.json"), "new-en");
        write(untouched, "old-ar");
        Files.createDirectory(targetDir.resolve("en.json"));
        write(targetDir.resolve("en.json").resolve("keep"), "blocking directory");
        final FileTime before = FileTime.fromMillis(1_000_000_000_000L);
        Files.setLastModifiedTime(untouched, before);

        try {
            FileUtils.replaceFiles(stagingDir, Arrays.asList(targetDir.resolve("en.json"), untouched));
            Assert.fail("A failed first move must abort the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("the untouched file must keep its content", "old-ar", read(untouched));
        Assert.assertEquals("a target whose move was never attempted must not be rewritten",
                before, Files.getLastModifiedTime(untouched));
        Assert.assertTrue("the blocking path must be left untouched", Files.isDirectory(targetDir.resolve("en.json")));
    }

    @Test
    public void deleteRecursively_removesNestedDirectoryTree() throws Exception {
        Path root = tempFolder.newFolder("root").toPath();
        Path nestedDir = Files.createDirectories(root.resolve("nested/deeper"));
        write(root.resolve("top.txt"), "top");
        write(nestedDir.resolve("bottom.txt"), "bottom");

        FileUtils.deleteRecursively(root);

        Assert.assertFalse("the whole tree must be removed", Files.exists(root));
    }

    @Test
    public void deleteRecursively_ignoresMissingPath() {
        FileUtils.deleteRecursively(tempFolder.getRoot().toPath().resolve("does-not-exist"));
        FileUtils.deleteRecursively(null);
    }

    private static void write(Path file, String content) throws IOException {
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
