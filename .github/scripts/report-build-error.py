"""Expose useful Gradle diagnostics as a check annotation if a build fails."""
import sys
from pathlib import Path

lines = Path(sys.argv[1]).read_text(encoding="utf-8", errors="replace").splitlines()
# Include compiler diagnostics as well as Gradle's summary, without publishing the full log.
interesting = [line for line in lines if line.startswith(("e: ", "e: file:", "* What went wrong:", "> ", "FAILURE:")) or " error: " in line.lower()]
if not interesting:
    interesting = lines[-40:]
message = "\n".join(interesting[-35:])[-8000:]
message = message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
print("::error title=Gradle build diagnostics::" + message)
