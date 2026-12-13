package ru.morhollow.combat;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;

public final class PenaltyStore {
   private final Path directory;

   public PenaltyStore(Path var1) throws IOException {
      this.directory = var1;
      Files.createDirectories(var1);
   }

   private Path file(UUID var1) {
      return this.directory.resolve(var1.toString() + ".pending");
   }

   public void mark(UUID var1) throws IOException {
      try {
         Files.createFile(this.file(var1));
      } catch (FileAlreadyExistsException var3) {
         if (!Files.isRegularFile(this.file(var1), new LinkOption[0])) {
            throw var3;
         }
      }

   }

   public boolean pending(UUID var1) {
      return Files.isRegularFile(this.file(var1), new LinkOption[0]);
   }

   public boolean claim(UUID var1) throws IOException {
      return Files.deleteIfExists(this.file(var1));
   }
}
