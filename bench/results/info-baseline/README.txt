INFO logging baseline (archived 2026-12-26)
===========================================
These raw results were collected before the logging key was corrected.
The configs used level under logging.logger."root".console.level, which
ConfigLoader does not read; root level stayed at default INFO, so every
request emitted 2 INFO lines. Kept as the INFO-logging baseline for
comparison with the corrected WARN results in the parent directory.

File mapping:
  results-default.txt        default 22-thread pool, INFO, GET /users/1 gradient
  results-fixed.txt          fixed 22-thread pool, INFO, GET /users/1 gradient
  results-virtual.txt        virtual threads (200), INFO, GET /users/1 gradient
  results-scenarios.txt      fixed 22, INFO, endpoint scenarios at c=64/128
  results-peak.txt           fixed 22, INFO, peak at c=128
  repeat-fixed-get.txt       fixed 22, INFO, GET /users/1 c=64 x3
  repeat-fixed-post.txt      fixed 22, INFO, POST /users c=64 x3
  repeat-virtual-get.txt     virtual 200, INFO, GET /users/1 c=64 x3
  repeat-virtual-post.txt    virtual 200, INFO, POST /users c=64 x3
