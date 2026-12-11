# Share the benchmark harness through SAGE

chipbox and sage-sample each carried a copy of the benchmark harness, and the copies were drifting, so
VGLeadSheets does not add a third. SAGE owns the result schema, report math, diff and baseline CLI,
device script and device-side measuring code. Each app owns its Scenarios and thin
`scripts/benchmark/device-<axis>.sh` wrappers, because sagefarm calls those paths and reads the result
JSON, verdict lines and exit codes: that contract must not change. sage-sample migrates first to prove
the extraction; chipbox, with its audio axis and corpus, migrates later, so the schema must allow
axes that SAGE doesn't define.

## Update, 2026-12-03

SAGE's harness no longer records or compares Baselines: a run only measures. The diff and baseline CLI
described above are gone, and the wrappers no longer take `--record` or `--threshold`. The per-device
verdict line is now `<label>  measured`, and exit 1 means only that a measurement failed.
