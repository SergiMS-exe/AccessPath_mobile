# Xcode input placeholder

This directory is the default value of the `xcode-xip` flake input. It stays
empty on purpose so the checkout does not contain Apple's licensed archive.

Provide the archive in one of these ways:

```sh
# Runtime argument (no copy into the Nix store)
nix run .#ios-ipa -- /path/to/Xcode_27.1.xip

# Environment variable
XCODE_XIP=/path/to/Xcode_27.1.xip nix run .#ios-ipa

# Flake input override (the file is fetched into the Nix store)
nix run .#ios-ipa --override-input xcode-xip file+file:///path/to/Xcode_27.1.xip
```
