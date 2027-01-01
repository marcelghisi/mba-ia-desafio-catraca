<!-- isys:managed Fragment/practices/rules-tdd@v1 via Fragment/practices/rules-tdd@v1. Change it in the GitOps catalog, not here. -->

Work strictly test-first, one vertical slice at a time:
- RED: write the test first, run it, confirm it fails for the RIGHT reason (missing behaviour, not a compile error).
- GREEN: write the minimal production code to pass, run the test, confirm green.
- Derive assertions from the acceptance criteria, never from the implementation.
- Print an auditable SLICE line per RED and per GREEN (test name + the run result).
- Triangulate: add the next slice's test before generalising the code.
