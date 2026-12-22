; Instalator „Termo S0-40 by Paker” – NSIS 3, kodowanie UTF-8
Unicode true
ManifestDPIAware true
!define APPNAME "Termo S0-40 by Paker"
!define EXE "TermoS040.exe"
!ifndef VERSION
  !define VERSION "0.9.1"
!endif
!ifndef SRCDIR
  !define SRCDIR "..\dist\TermoS040"
!endif
!define UNINSTKEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\PakerTermo"

OutFile "Termo-Windows.exe"
InstallDir "$PROGRAMFILES64\Termo S0-40 by Paker"
InstallDirRegKey HKLM "${UNINSTKEY}" "InstallLocation"
RequestExecutionLevel admin
SetCompressor /SOLID lzma
SetCompressorDictSize 64
VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "${APPNAME}"
VIAddVersionKey "FileDescription" "Instalator ${APPNAME}"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "Copyright © 2026 PakerSoft (pakersoft.com) – licencja GPL v3"
VIAddVersionKey "CompanyName" "PakerSoft"

!include "MUI2.nsh"
!include "x64.nsh"
!include "FileFunc.nsh"
!include "LogicLib.nsh"
!include "nsDialogs.nsh"

!define MUI_ICON "icon.ico"
!define MUI_UNICON "icon.ico"
!define MUI_WELCOMEFINISHPAGE_BITMAP "welcome.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "welcome.bmp"
!define MUI_HEADERIMAGE
!define MUI_HEADERIMAGE_RIGHT
!define MUI_HEADERIMAGE_BITMAP "header.bmp"
!define MUI_ABORTWARNING
!define MUI_LANGDLL_REGISTRY_ROOT "HKLM"
!define MUI_LANGDLL_REGISTRY_KEY "Software\Paker\Termo"
!define MUI_LANGDLL_REGISTRY_VALUENAME "InstallerLanguage"

!define MUI_WELCOMEPAGE_TITLE "$(T_WELCOME)"
!define MUI_WELCOMEPAGE_TEXT "$(T_WELCOME_TEXT)"

!define MUI_PAGE_CUSTOMFUNCTION_SHOW WelcomeAnimShow
!define MUI_PAGE_CUSTOMFUNCTION_LEAVE WelcomeAnimLeave
!insertmacro MUI_PAGE_WELCOME
Page custom LangPageShow LangPageLeave

; ───── animowany ekran powitalny (4 klatki, kolejność tam i z powrotem) ─────
Var AnimIdx
Var AnimImg
Function WelcomeAnimShow
  InitPluginsDir
  File "/oname=$PLUGINSDIR\wa1.bmp" "welcome-1.bmp"
  File "/oname=$PLUGINSDIR\wa2.bmp" "welcome-2.bmp"
  File "/oname=$PLUGINSDIR\wa3.bmp" "welcome-3.bmp"
  File "/oname=$PLUGINSDIR\wa4.bmp" "welcome-4.bmp"
  StrCpy $AnimIdx 0
  StrCpy $AnimImg ""
  ; Play only when Windows allows client-area animation.
  Push $0
  Push $1
  System::Call 'user32::SystemParametersInfoW(i 0x1042, i 0, *i .r0, i 0)i.r1'
  ${If} $1 != 0
  ${AndIf} $0 != 0
    ${NSD_CreateTimer} WelcomeAnimTick 250
  ${EndIf}
  Pop $1
  Pop $0
FunctionEnd
Function WelcomeAnimTick
  Push $0
  IntOp $AnimIdx $AnimIdx + 1
  ${If} $AnimIdx >= 6
    ${NSD_KillTimer} WelcomeAnimTick
    StrCpy $AnimIdx 0
  ${EndIf}
  ${If} $AnimIdx > 3
    IntOp $0 7 - $AnimIdx
  ${Else}
    IntOp $0 $AnimIdx + 1
  ${EndIf}
  ${If} $AnimImg != ""
    ${NSD_FreeImage} $AnimImg
  ${EndIf}
  ${NSD_SetStretchedImage} $mui.WelcomePage.Image "$PLUGINSDIR\wa$0.bmp" $AnimImg
  Pop $0
FunctionEnd
Function WelcomeAnimLeave
  ${NSD_KillTimer} WelcomeAnimTick
FunctionEnd

!insertmacro MUI_PAGE_LICENSE "license.txt"
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES

!define MUI_FINISHPAGE_TITLE "$(T_FINISH)"
!define MUI_FINISHPAGE_TEXT "$(T_FINISH_TEXT)"
!define MUI_FINISHPAGE_RUN ""
!define MUI_FINISHPAGE_RUN_TEXT "$(T_RUN)"
!define MUI_FINISHPAGE_RUN_FUNCTION RunAsUser
!define MUI_PAGE_CUSTOMFUNCTION_SHOW FinishImgShow
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!define LP_FULL
!insertmacro MUI_LANGUAGE "English"
!insertmacro MUI_LANGUAGE "Polish"
!insertmacro MUI_LANGUAGE "German"
!insertmacro MUI_LANGUAGE "French"
!insertmacro MUI_LANGUAGE "Spanish"
!insertmacro MUI_LANGUAGE "Italian"
!insertmacro MUI_LANGUAGE "PortugueseBR"
!insertmacro MUI_LANGUAGE "Dutch"
!insertmacro MUI_LANGUAGE "Czech"
!insertmacro MUI_LANGUAGE "Slovak"
!insertmacro MUI_LANGUAGE "Ukrainian"
!insertmacro MUI_LANGUAGE "Russian"
!insertmacro MUI_LANGUAGE "Turkish"
!insertmacro MUI_LANGUAGE "SimpChinese"
!include "langpage.nsh"
!insertmacro MUI_RESERVEFILE_LANGDLL

LangString APPTITLE ${LANG_ENGLISH} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_ENGLISH} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_ENGLISH} "A free program for InfiRay S0-40 USB thermal cameras (QianLi Super Cam X), from the Paker family – no account needed.$\r$\n$\r$\nLive view, temperature at a point and in an area, pictures and recordings.$\r$\n$\r$\nClick Next to continue."
LangString T_FINISH_TEXT ${LANG_ENGLISH} "Termo S0-40 by Paker is installed.$\r$\n$\r$\nConnect the camera to a USB port. Measurements stay on your computer."
LangString T_RUN ${LANG_ENGLISH} "Run Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_ENGLISH} "USB thermal camera"
LangString APPTITLE ${LANG_POLISH} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_POLISH} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_POLISH} "Darmowy program do kamer termowizyjnych USB InfiRay S0-40 (QianLi Super Cam X) z rodziny Paker – bez konta.$\r$\n$\r$\nObraz na żywo, temperatura w punkcie i w obszarze, zdjęcia i nagrania.$\r$\n$\r$\nKliknij Dalej, aby kontynuować."
LangString T_FINISH_TEXT ${LANG_POLISH} "Termo S0-40 by Paker jest zainstalowany.$\r$\n$\r$\nPodłącz kamerę do portu USB. Pomiary zostają na Twoim komputerze."
LangString T_RUN ${LANG_POLISH} "Uruchom Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_POLISH} "Kamera termowizyjna USB"
LangString APPTITLE ${LANG_GERMAN} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_GERMAN} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_GERMAN} "Kostenloses Programm für USB-Wärmebildkameras InfiRay S0-40 (QianLi Super Cam X) aus der Paker-Familie – ohne Konto.$\r$\n$\r$\nLivebild, Temperatur an einem Punkt und in einem Bereich, Bilder und Aufnahmen.$\r$\n$\r$\nKlicken Sie auf Weiter."
LangString T_FINISH_TEXT ${LANG_GERMAN} "Termo S0-40 by Paker wurde installiert.$\r$\n$\r$\nSchließen Sie die Kamera an einen USB-Anschluss an. Messungen bleiben auf Ihrem Computer."
LangString T_RUN ${LANG_GERMAN} "Termo S0-40 by Paker starten"
LangString M_SHORTCUT ${LANG_GERMAN} "USB-Wärmebildkamera"
LangString APPTITLE ${LANG_FRENCH} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_FRENCH} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_FRENCH} "Programme gratuit pour les caméras thermiques USB InfiRay S0-40 (QianLi Super Cam X), de la famille Paker – sans compte.$\r$\n$\r$\nImage en direct, température en un point et dans une zone, photos et enregistrements.$\r$\n$\r$\nCliquez sur Suivant pour continuer."
LangString T_FINISH_TEXT ${LANG_FRENCH} "Termo S0-40 by Paker est installé.$\r$\n$\r$\nBranchez la caméra sur un port USB. Les mesures restent sur votre ordinateur."
LangString T_RUN ${LANG_FRENCH} "Lancer Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_FRENCH} "Caméra thermique USB"
LangString APPTITLE ${LANG_SPANISH} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_SPANISH} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_SPANISH} "Programa gratuito para cámaras térmicas USB InfiRay S0-40 (QianLi Super Cam X) de la familia Paker, sin cuenta.$\r$\n$\r$\nImagen en directo, temperatura en un punto y en un área, fotos y grabaciones.$\r$\n$\r$\nHaz clic en Siguiente para continuar."
LangString T_FINISH_TEXT ${LANG_SPANISH} "Termo S0-40 by Paker está instalado.$\r$\n$\r$\nConecta la cámara a un puerto USB. Las mediciones se quedan en tu equipo."
LangString T_RUN ${LANG_SPANISH} "Ejecutar Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_SPANISH} "Cámara térmica USB"
LangString APPTITLE ${LANG_ITALIAN} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_ITALIAN} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_ITALIAN} "Programma gratuito per termocamere USB InfiRay S0-40 (QianLi Super Cam X) della famiglia Paker, senza account.$\r$\n$\r$\nImmagine dal vivo, temperatura in un punto e in un’area, foto e registrazioni.$\r$\n$\r$\nFai clic su Avanti per continuare."
LangString T_FINISH_TEXT ${LANG_ITALIAN} "Termo S0-40 by Paker è installato.$\r$\n$\r$\nCollega la termocamera a una porta USB. Le misurazioni restano sul tuo computer."
LangString T_RUN ${LANG_ITALIAN} "Avvia Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_ITALIAN} "Termocamera USB"
LangString APPTITLE ${LANG_PORTUGUESEBR} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_PORTUGUESEBR} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_PORTUGUESEBR} "Programa gratuito para câmeras térmicas USB InfiRay S0-40 (QianLi Super Cam X) da família Paker – sem conta.$\r$\n$\r$\nImagem ao vivo, temperatura em um ponto e em uma área, fotos e gravações.$\r$\n$\r$\nClique em Avançar para continuar."
LangString T_FINISH_TEXT ${LANG_PORTUGUESEBR} "Termo S0-40 by Paker foi instalado.$\r$\n$\r$\nConecte a câmera a uma porta USB. As medições ficam no seu computador."
LangString T_RUN ${LANG_PORTUGUESEBR} "Executar Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_PORTUGUESEBR} "Câmera térmica USB"
LangString APPTITLE ${LANG_DUTCH} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_DUTCH} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_DUTCH} "Gratis programma voor InfiRay S0-40 USB-warmtebeeldcamera’s (QianLi Super Cam X) uit de Paker-familie – zonder account.$\r$\n$\r$\nLivebeeld, temperatuur op een punt en in een gebied, foto’s en opnamen.$\r$\n$\r$\nKlik op Volgende om door te gaan."
LangString T_FINISH_TEXT ${LANG_DUTCH} "Termo S0-40 by Paker is geïnstalleerd.$\r$\n$\r$\nSluit de camera aan op een USB-poort. Metingen blijven op uw computer."
LangString T_RUN ${LANG_DUTCH} "Termo S0-40 by Paker starten"
LangString M_SHORTCUT ${LANG_DUTCH} "USB-warmtebeeldcamera"
LangString APPTITLE ${LANG_CZECH} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_CZECH} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_CZECH} "Bezplatný program pro USB termokamery InfiRay S0-40 (QianLi Super Cam X) z rodiny Paker – bez účtu.$\r$\n$\r$\nŽivý obraz, teplota v bodě a v oblasti, snímky a nahrávky.$\r$\n$\r$\nPokračujte tlačítkem Další."
LangString T_FINISH_TEXT ${LANG_CZECH} "Termo S0-40 by Paker je nainstalován.$\r$\n$\r$\nPřipojte kameru k portu USB. Měření zůstávají ve vašem počítači."
LangString T_RUN ${LANG_CZECH} "Spustit Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_CZECH} "USB termokamera"
LangString APPTITLE ${LANG_SLOVAK} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_SLOVAK} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_SLOVAK} "Bezplatný program pre USB termokamery InfiRay S0-40 (QianLi Super Cam X) z rodiny Paker – bez účtu.$\r$\n$\r$\nŽivý obraz, teplota v bode a v oblasti, snímky a nahrávky.$\r$\n$\r$\nPokračujte tlačidlom Ďalej."
LangString T_FINISH_TEXT ${LANG_SLOVAK} "Termo S0-40 by Paker je nainštalovaný.$\r$\n$\r$\nPripojte kameru k portu USB. Merania zostávajú vo vašom počítači."
LangString T_RUN ${LANG_SLOVAK} "Spustiť Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_SLOVAK} "USB termokamera"
LangString APPTITLE ${LANG_UKRAINIAN} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_UKRAINIAN} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_UKRAINIAN} "Безкоштовна програма для USB-тепловізорів InfiRay S0-40 (QianLi Super Cam X) родини Paker – без облікового запису.$\r$\n$\r$\nЗображення наживо, температура в точці та в області, знімки й записи.$\r$\n$\r$\nНатисніть «Далі», щоб продовжити."
LangString T_FINISH_TEXT ${LANG_UKRAINIAN} "Termo S0-40 by Paker встановлено.$\r$\n$\r$\nПідключіть камеру до порту USB. Вимірювання залишаються на вашому комп’ютері."
LangString T_RUN ${LANG_UKRAINIAN} "Запустити Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_UKRAINIAN} "USB-тепловізор"
LangString APPTITLE ${LANG_RUSSIAN} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_RUSSIAN} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_RUSSIAN} "Бесплатная программа для USB-тепловизоров InfiRay S0-40 (QianLi Super Cam X) семейства Paker – без учётной записи.$\r$\n$\r$\nИзображение в реальном времени, температура в точке и в области, снимки и записи.$\r$\n$\r$\nНажмите «Далее», чтобы продолжить."
LangString T_FINISH_TEXT ${LANG_RUSSIAN} "Termo S0-40 by Paker установлен.$\r$\n$\r$\nПодключите камеру к порту USB. Измерения остаются на вашем компьютере."
LangString T_RUN ${LANG_RUSSIAN} "Запустить Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_RUSSIAN} "USB-тепловизор"
LangString APPTITLE ${LANG_TURKISH} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_TURKISH} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_TURKISH} "Paker ailesinden InfiRay S0-40 (QianLi Super Cam X) USB termal kameralar için ücretsiz program – hesap gerekmez.$\r$\n$\r$\nCanlı görüntü, noktada ve alanda sıcaklık, fotoğraf ve kayıt.$\r$\n$\r$\nDevam etmek için İleri’ye tıklayın."
LangString T_FINISH_TEXT ${LANG_TURKISH} "Termo S0-40 by Paker kuruldu.$\r$\n$\r$\nKamerayı bir USB bağlantı noktasına takın. Ölçümler bilgisayarınızda kalır."
LangString T_RUN ${LANG_TURKISH} "Termo S0-40 by Paker uygulamasını çalıştır"
LangString M_SHORTCUT ${LANG_TURKISH} "USB termal kamera"
LangString APPTITLE ${LANG_SIMPCHINESE} "Termo S0-40 by Paker"
LangString T_WELCOME ${LANG_SIMPCHINESE} "Termo S0-40 by Paker"
LangString T_WELCOME_TEXT ${LANG_SIMPCHINESE} "Paker 系列免费软件，用于 InfiRay S0-40（QianLi Super Cam X）USB 热像仪，无需账号。$\r$\n$\r$\n实时画面、点温和区域温度、拍照和录像。$\r$\n$\r$\n点击“下一步”继续。"
LangString T_FINISH_TEXT ${LANG_SIMPCHINESE} "Termo S0-40 by Paker 已安装。$\r$\n$\r$\n请将热像仪连接到 USB 端口。测量数据保存在您的电脑上。"
LangString T_RUN ${LANG_SIMPCHINESE} "运行 Termo S0-40 by Paker"
LangString M_SHORTCUT ${LANG_SIMPCHINESE} "USB 热像仪"
LangString T_FINISH ${LANG_POLISH} "Gotowe"
LangString T_FINISH ${LANG_ENGLISH} "Done"
LangString M_X64 ${LANG_POLISH} "Ten program wymaga 64-bitowego Windows 10 lub 11."
LangString M_X64 ${LANG_ENGLISH} "This program requires 64-bit Windows 10 or 11."
LangString T_FINISH ${LANG_GERMAN} "Fertig"
LangString M_X64 ${LANG_GERMAN} "Dieses Programm benötigt Windows 10 oder 11 (64 Bit)."
LangString T_FINISH ${LANG_FRENCH} "Terminé"
LangString M_X64 ${LANG_FRENCH} "Ce programme nécessite Windows 10 ou 11 en 64 bits."
LangString T_FINISH ${LANG_SPANISH} "Listo"
LangString M_X64 ${LANG_SPANISH} "Este programa requiere Windows 10 u 11 de 64 bits."
LangString T_FINISH ${LANG_ITALIAN} "Fine"
LangString M_X64 ${LANG_ITALIAN} "Questo programma richiede Windows 10 o 11 a 64 bit."
LangString T_FINISH ${LANG_PORTUGUESEBR} "Concluído"
LangString M_X64 ${LANG_PORTUGUESEBR} "Este programa requer Windows 10 ou 11 de 64 bits."
LangString T_FINISH ${LANG_DUTCH} "Klaar"
LangString M_X64 ${LANG_DUTCH} "Dit programma vereist 64-bits Windows 10 of 11."
LangString T_FINISH ${LANG_CZECH} "Hotovo"
LangString M_X64 ${LANG_CZECH} "Tento program vyžaduje 64bitový Windows 10 nebo 11."
LangString T_FINISH ${LANG_SLOVAK} "Hotovo"
LangString M_X64 ${LANG_SLOVAK} "Tento program vyžaduje 64-bitový Windows 10 alebo 11."
LangString T_FINISH ${LANG_UKRAINIAN} "Готово"
LangString M_X64 ${LANG_UKRAINIAN} "Для програми потрібна 64-бітна Windows 10 або 11."
LangString T_FINISH ${LANG_RUSSIAN} "Готово"
LangString M_X64 ${LANG_RUSSIAN} "Для программы нужна 64-разрядная Windows 10 или 11."
LangString T_FINISH ${LANG_TURKISH} "Bitti"
LangString M_X64 ${LANG_TURKISH} "Bu program 64 bit Windows 10 veya 11 gerektirir."
LangString T_FINISH ${LANG_SIMPCHINESE} "完成"
LangString M_X64 ${LANG_SIMPCHINESE} "本程序需要 64 位 Windows 10 或 11。"
Name "$(APPTITLE)"
BrandingText "$(APPTITLE) ${VERSION}"


; Uruchomienie programu na koncie użytkownika (bez uprawnień administratora) – przez Eksploratora.
Function RunAsUser
  Exec '"$WINDIR\explorer.exe" "$INSTDIR\${EXE}"'
FunctionEnd

Var FinImg
Function FinishImgShow
  InitPluginsDir
  File "/oname=$PLUGINSDIR\fin.bmp" "welcome.bmp"
  ${NSD_SetStretchedImage} $mui.FinishPage.Image "$PLUGINSDIR\fin.bmp" $FinImg
FunctionEnd

Section "Program" SecMain
  SectionIn RO
  SetShellVarContext all
  ; zamknij działającą wersję (aktualizacja)
  nsExec::Exec 'taskkill /im "${EXE}" /f'
  Sleep 400
  ; folder instalacji zawsze kończy się na „Termo S0-40 by Paker” – odinstalowanie nie usunie cudzych plików
  ${GetFileName} "$INSTDIR" $0
  ${If} $0 != "Termo S0-40 by Paker"
    StrCpy $INSTDIR "$INSTDIR\Termo S0-40 by Paker"
  ${EndIf}
  SetOutPath "$INSTDIR"
    File /r /x "*.pdb" "${SRCDIR}\*.*"
  File "license.txt"
  WriteUninstaller "$INSTDIR\Odinstaluj.exe"

  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\App Paths\${EXE}" "" "$INSTDIR\${EXE}"
  Delete "$SMPROGRAMS\Termo S0-40 by Paker.lnk"
  CreateShortCut "$SMPROGRAMS\$(APPTITLE).lnk" "$INSTDIR\${EXE}" "" "$INSTDIR\${EXE}" 0 SW_SHOWNORMAL "" "$(M_SHORTCUT)"

  WriteRegStr HKLM "${UNINSTKEY}" "DisplayName" "$(APPTITLE)"
  WriteRegStr HKLM "${UNINSTKEY}" "DisplayIcon" "$INSTDIR\${EXE},0"
  WriteRegStr HKLM "${UNINSTKEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKLM "${UNINSTKEY}" "Publisher" "pakersoft.com"
  WriteRegStr HKLM "${UNINSTKEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKLM "${UNINSTKEY}" "UninstallString" '"$INSTDIR\Odinstaluj.exe"'
  WriteRegStr HKLM "${UNINSTKEY}" "QuietUninstallString" '"$INSTDIR\Odinstaluj.exe" /S'
  WriteRegDWORD HKLM "${UNINSTKEY}" "NoModify" 1
  WriteRegDWORD HKLM "${UNINSTKEY}" "NoRepair" 1
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  WriteRegDWORD HKLM "${UNINSTKEY}" "EstimatedSize" "$0"

  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
SectionEnd

; po cichej aktualizacji z programu (/S /RUN) – uruchom nową wersję na koncie użytkownika
Function .onInstSuccess
  ${GetParameters} $R0
  ClearErrors
  ${GetOptions} $R0 "/RUN" $R1
  ${IfNot} ${Errors}
    Exec '"$WINDIR\explorer.exe" "$INSTDIR\${EXE}"'
  ${EndIf}
FunctionEnd

Function .onInit
  Call LangParse
  ${IfNot} ${RunningX64}
    MessageBox MB_ICONSTOP "$(M_X64)"
    Abort
  ${EndIf}
  SetRegView 64
FunctionEnd

Function un.onInit
  !insertmacro MUI_UNGETLANGUAGE
  SetRegView 64
FunctionEnd

Section "Uninstall"
  SetShellVarContext all
  nsExec::Exec 'taskkill /im "${EXE}" /f'
  Sleep 300
  DeleteRegKey HKLM "Software\Microsoft\Windows\CurrentVersion\App Paths\${EXE}"
  DeleteRegKey HKLM "Software\Paker\Termo"
  Delete "$SMPROGRAMS\Termo S0-40 by Paker.lnk"
  !include "uninstall-files.nsh"
  Delete "$INSTDIR\Odinstaluj.exe"
  RMDir "$INSTDIR"
  DeleteRegKey HKLM "${UNINSTKEY}"
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
SectionEnd
