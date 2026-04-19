#!/usr/bin/env ruby
# Adds a Run Script build phase that copies the on-device Gemma model
# from the gitignored project-root `model/` dir into the built .app
# bundle at build time. The Swift bridge file itself is auto-picked up
# by Xcode 16's synchronized iosApp/ folder.
#
# Idempotent: running twice does not create duplicate phases.
require 'xcodeproj'

project_path = File.expand_path('iosApp.xcodeproj', __dir__)
project = Xcodeproj::Project.open(project_path)

target = project.targets.find { |t| t.name == 'iosApp' }
raise 'Could not find iosApp target' unless target

# --- Add a Run Script build phase that copies the model into the bundle ---

phase_name = 'Copy Gemma .bin into bundle (from project-root model/)'
existing_phase = target.shell_script_build_phases.find { |p| p.name == phase_name }

script = <<~SH
  set -euo pipefail

  MODEL_DIR="${SRCROOT}/../model"
  if [ ! -d "$MODEL_DIR" ]; then
    echo "warning: No model/ dir at $MODEL_DIR; on-device inference will be disabled."
    exit 0
  fi

  MODEL_FILE=$(/usr/bin/find "$MODEL_DIR" -maxdepth 1 -name '*.bin' | /usr/bin/head -n 1)
  if [ -z "$MODEL_FILE" ]; then
    echo "warning: No .bin found in $MODEL_DIR; on-device inference will be disabled."
    exit 0
  fi

  DEST="${TARGET_BUILD_DIR}/${UNLOCALIZED_RESOURCES_FOLDER_PATH}/$(basename "$MODEL_FILE")"
  echo "Copying $(basename "$MODEL_FILE") -> $DEST"
  mkdir -p "${TARGET_BUILD_DIR}/${UNLOCALIZED_RESOURCES_FOLDER_PATH}"

  # Skip copy if destination is newer than source (bin files are huge).
  if [ -f "$DEST" ] && [ "$DEST" -nt "$MODEL_FILE" ]; then
    echo "Bundle already has up-to-date copy; skipping."
    exit 0
  fi

  /bin/cp "$MODEL_FILE" "$DEST"
SH

if existing_phase
  existing_phase.shell_script = script
else
  phase = target.new_shell_script_build_phase(phase_name)
  phase.shell_script = script
  # Run before Kotlin framework embed (so any warning is visible early);
  # after Copy Bundle Resources so it can't collide with asset copying.
  phase.show_env_vars_in_log = '0'
end

project.save
puts "Updated #{project_path}"
puts " - run script phase: '#{phase_name}'"
