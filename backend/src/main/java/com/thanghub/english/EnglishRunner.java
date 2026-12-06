package com.thanghub.english;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Runs the model's work off the request, one note at a time. Tests turn it off to run the work in place. */
@Component
class EnglishRunner {
    private final boolean async;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "english-lessons");
        t.setDaemon(true);
        return t;
    });

    EnglishRunner(@Value("${app.english.async:true}") boolean async) {
        this.async = async;
    }

    void run(Runnable work) {
        if (async) {
            worker.execute(work);
        } else {
            work.run();
        }
    }
}
