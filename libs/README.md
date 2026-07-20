# Optional offline build cache

Jars in this directory are an optional, ignored offline cache and are not distributed in the source repository.
When they are absent, Gradle resolves the pinned dependencies from Maven Central, PaperMC, and CodeMC. Every
third-party artifact retains its original license.

PacketEvents itself remains a required external server plugin and is not shaded.
