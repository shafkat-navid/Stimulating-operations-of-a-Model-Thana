package com.example.modelthana.navid.model;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

public final class FileHandler {
    private FileHandler() {
    }

    public static void saveObject(Serializable value, Path file) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);

        boolean append = Files.exists(file) && Files.size(file) > 0;
        try (OutputStream output = Files.newOutputStream(file, StandardOpenOption.CREATE,
                StandardOpenOption.WRITE, StandardOpenOption.APPEND);
             ObjectOutputStream objects = append
                     ? new AppendableObjectOutputStream(output)
                     : new ObjectOutputStream(output)) {
            objects.writeObject(value);
            objects.flush();
        }
    }

    public static <T> List<T> readObjects(Path file, Class<T> type) throws IOException {
        if (!Files.exists(file)) return List.of();

        List<T> values = new ArrayList<>();
        try (ObjectInputStream objects = new ObjectInputStream(Files.newInputStream(file))) {
            objects.setObjectInputFilter(info -> {
                if (info.depth() > 5 || info.references() > 100_000) return ObjectInputFilter.Status.REJECTED;
                Class<?> serializedClass = info.serialClass();
                if (serializedClass == null) return ObjectInputFilter.Status.UNDECIDED;
                return serializedClass == SavedRecord.class || serializedClass == String.class
                        ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
            });
            while (true) {
                Object value;
                try {
                    value = objects.readObject();
                } catch (EOFException endOfFile) {
                    break;
                } catch (ClassNotFoundException ex) {
                    throw new IOException("Unknown object type in binary data file " + file + ".", ex);
                }
                if (!type.isInstance(value)) {
                    throw new IOException("Unexpected object type in binary data file " + file + ".");
                }
                values.add(type.cast(value));
            }
        }
        return List.copyOf(values);
    }
}
