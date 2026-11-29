package com.example.modelthana.navid.model;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;

final class AppendableObjectOutputStream extends ObjectOutputStream {
    AppendableObjectOutputStream(OutputStream output) throws IOException {
        super(output);
    }

    @Override
    protected void writeStreamHeader() throws IOException {
        reset();
    }
}
