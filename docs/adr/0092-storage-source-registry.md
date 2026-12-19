# ADR 0092: Storage sources come from providers through one registry

- Status: accepted, 18 Dec 2026. Changes ADR 0049 (the storage source hook).
- Decision D151.

## Context

One source class was one account, fixed when the app was built (`Set<StorageSource>`). Seven classes searched that raw set and left out a source of the phone that nothing read. A second account of one kind could not exist.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| A `StorageProvider` for each kind of storage gives its sources as they are now. `StorageSources` is the one class that answers which sources there are | One source object that holds all accounts and splits the path by account. A `core:storage` module | Accounts can change while the app runs and no saved path changes. A module of its own would need both Room and Media3 |
| The contract is in `core:domain/storage` | Keep it in `premium`, `model` and `repository` | It is one thing, and the debug build and the tests use it too |
| `StorageSources.all()` leaves out an id that cannot be part of an address and the id `local`, keeps the first of a repeated id and sorts by id | Fail on a faulty provider | One faulty provider must not stop the others, and no file is scanned twice |
| `LocalStorageSource` is removed. The phone keeps its MediaStore path | Keep it in the registry and leave it out in every user | Nothing read it |
| The S3 provider gives its one source also with no connection | Give none until connected | The saved songs of a source that lists nothing are handled as before |
| `CloudSetup` has an `order`, and the first screens show one button for each available setup | One button for the first setup | With more than one kind, each must be offered |

The registry is made by a Hilt `@Provides` in `core:data`, because `core:domain` is plain Kotlin with no injection library.

## What follows

- A source added while the app runs is found by the next scan, play, cover and download.
- Changes are still announced by the source's own code.
