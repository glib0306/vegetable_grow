# Project-specific ProGuard rules.

# FR-035: the activity log names each change after the VgiRepository method that saved it.
-keepclassmembernames class com.vgi.data.repository.VgiRepository { public *; }
