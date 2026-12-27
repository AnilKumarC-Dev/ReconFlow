# ReconFlow sample feeds

Upload each internal/external pair together in the Import screen:

- `success_internal.csv` + `success_external.csv`: all three trades match.
- `exceptions_internal.csv` + `exceptions_external.csv`: one multi-field mismatch, one missing external trade, one missing internal trade, and one match.
- `server-validation-fail_internal.csv` + `server-validation-fail_external.csv`: browser pre-validation passes, but server validation rejects the internal feed for excessive price precision and an unsupported currency.

A reconciliation run that ends in `FAILED` is caused by a service/runtime failure, not by valid sample feed contents. These files exercise matching exceptions and import-validation failure.
