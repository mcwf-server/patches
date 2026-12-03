{ pkgs, lib, ... }:

let
  jdk25 = pkgs.jdk25; # Minecraft 26.2 / Fabric

  # Native libraries LWJGL/GLFW/OpenAL dlopen at runtime for client runs (NixOS has no global /usr/lib).
  runtimeLibs = with pkgs; [
    libGL
    vulkan-loader
    glfw3-minecraft
    openal
    libpulseaudio
    alsa-lib
    flite
    udev
    libxkbcommon
    wayland
    xorg.libX11
    xorg.libXext
    xorg.libXcursor
    xorg.libXrandr
    xorg.libXxf86vm
    xorg.libXi
  ];
in
{
  languages.java = {
    enable = true;
    jdk.package = jdk25;
    # The checked-in ./gradlew wrapper pins Gradle.
    gradle.enable = false;
    lsp = {
      enable = true;
      package = pkgs.jdt-language-server;
    };
  };

  packages = [
    pkgs.git
    pkgs.xvfb # headless X server for the client gametests
  ];

  env = {
    JDK25 = "${jdk25.home}";
    LD_LIBRARY_PATH = lib.makeLibraryPath runtimeLibs;
  };

  enterShell = ''
    echo "mcwf-patches dev shell: JDK25=$JDK25"
  '';
}
