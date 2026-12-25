#!/bin/sh
# 在 Linux 上用 mono 的 mcs 編出 Windows 的 exe（用系統內建的 .NET Framework 4.8 執行）
set -e
cd "$(dirname "$0")"
refs=bin/refs
if [ ! -f $refs/PresentationFramework.dll ]; then
    mkdir -p $refs
    curl -fsSL -o bin/net48.nupkg https://api.nuget.org/v3-flatcontainer/microsoft.netframework.referenceassemblies.net48/1.0.3/microsoft.netframework.referenceassemblies.net48.1.0.3.nupkg
    for d in mscorlib System System.Core System.Xml System.Xaml System.Net.Http System.Web.Extensions WindowsBase PresentationCore PresentationFramework; do
        unzip -p bin/net48.nupkg "build/.NETFramework/v4.8/$d.dll" > $refs/$d.dll
    done
fi
r=""
for d in $refs/*.dll; do r="$r -r:$d"; done
mcs -nologo -noconfig -nostdlib -utf8output -codepage:utf8 -target:winexe $r \
    -resource:Window.xaml,Window.xaml ${DEFINES:+-define:$DEFINES} \
    -out:${OUT:-DiscordSender.exe} Api.cs App.cs
