// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include <QString>
#include <QStringList>
namespace PdfSandbox {
// Fixed production mounts, no host home, network sharing or writable host directory.
QStringList arguments(const QString &snapshot);
QStringList limits();
bool selfTest(const QString &fixture);
}
