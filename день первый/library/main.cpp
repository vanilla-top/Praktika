#include "library.h"
#include <iostream>
#include <sstream>
#include <cstdlib>
#ifdef _WIN32
#include <windows.h>
#endif
using namespace std;

int main() {
#ifdef _WIN32
    SetConsoleCP(CP_UTF8);
    SetConsoleOutputCP(CP_UTF8);
#endif
    try {
        Library library;
        while (true) {
            cout << "\n1. Добавить   2. Каталог   3. Найти   4. Выдать   5. Вернуть   6. Книги на руках   0. Выход\n";
            string cmd = ask("Ваш выбор: ");
            if (cmd == "0") break;
            if (cmd == "1") {
                string title = ask("Название: ");
                library.add_book(title, ask("Автор: "));
            } else if (cmd == "2") library.show_catalog();
            else if (cmd == "3") library.search_books(ask("Название или автор (учитывается регистр): "));
            else if (cmd == "6") library.show_loans();
            else if (cmd == "4" || cmd == "5") {
                istringstream input(ask("Номер книги: "));
                int id;
                char extra;
                if (!(input >> id) || (input >> extra)) {
                    cout << "Введите целое число.\n";
                    continue;
                }
                if (cmd == "4") library.issue_book(id, ask("Читатель: "));
                else library.return_book(id);
            } else cout << "Выберите пункт из меню.\n";
        }
    } catch (const exception& e) {
        cerr << e.what() << '\n';
        return 1;
    }
}

